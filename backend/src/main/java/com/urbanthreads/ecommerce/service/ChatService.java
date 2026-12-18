package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.ChatRequest;
import com.urbanthreads.ecommerce.dto.ChatResponse;
import com.urbanthreads.ecommerce.dto.FaqRequest;
import com.urbanthreads.ecommerce.dto.ProductResponse;
import com.urbanthreads.ecommerce.entity.*;
import com.urbanthreads.ecommerce.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private static final List<String> DEFAULT_QUICK_REPLIES = List.of(
            "Track Order",
            "Size Help",
            "Return",
            "Payment",
            "Support"
    );

    private static final List<String> SUPPORT_OPTIONS = List.of(
            "Email: support@shopkart.com",
            "Track Order in My Orders",
            "Try: 'Show shirts under 1500'",
            "Ask about Return Policy or COD"
    );

    private static final Pattern MAX_PRICE_PATTERN = Pattern.compile(
            "(?:under|below|less than|within|upto|up to|max|budget|cheaper than|<=|<)\\s*(?:rs\\.?|inr|₹)?\\s*(\\d{2,6})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MIN_PRICE_PATTERN = Pattern.compile(
            "(?:above|over|more than|greater than|>=|>)\\s*(?:rs\\.?|inr|₹)?\\s*(\\d{2,6})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern STANDALONE_PRICE_PATTERN = Pattern.compile(
            "(?:rs\\.?|inr|₹)\\s*(\\d{2,6})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> APPAREL_TERMS = Set.of(
            "shirt", "shirts", "tee", "tees", "tshirt", "tshirts", "t-shirt", "t-shirts",
            "hoodie", "hoodies", "jacket", "jackets", "coat", "coats", "sweater", "sweaters",
            "parka", "cardigan", "trench", "dress", "dresses", "blouse", "skirt", "skirts",
            "top", "tops", "jeans", "trouser", "trousers", "chino", "chinos", "cargo", "jogger", "joggers",
            "blazer", "polo", "henley", "shacket", "kurta", "kurtas", "saree", "lehenga", "sherwani",
            "anarkali", "ethnic", "festive", "winter", "kids", "kid", "child", "children",
            "women", "womens", "men", "mens", "streetwear", "clothing", "clothes", "apparel", "products"
    );

    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final FaqRepository faqRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final GeminiChatService geminiChatService;

    public ChatService(ChatSessionRepository sessionRepository,
                       ChatMessageRepository messageRepository,
                       FaqRepository faqRepository,
                       ProductRepository productRepository,
                       ProductService productService,
                       OrderRepository orderRepository,
                       UserRepository userRepository,
                       GeminiChatService geminiChatService) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.faqRepository = faqRepository;
        this.productRepository = productRepository;
        this.productService = productService;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.geminiChatService = geminiChatService;
    }

    @Transactional
    public ChatResponse handleUserMessage(ChatRequest request, String authenticatedUsername) {
        String rawMsg = request != null && request.getMessage() != null ? request.getMessage().trim() : "";
        if (rawMsg.isEmpty()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }

        User currentUser = authenticatedUsername != null
                ? userRepository.findByUsername(authenticatedUsername).orElse(null)
                : null;

        ChatSession session = resolveOrCreateSession(
                request != null ? request.getSessionKey() : null,
                request != null ? request.getChannel() : null,
                currentUser
        );

        String lower = rawMsg.toLowerCase(Locale.ROOT);
        ChatEvaluation eval = evaluateMessage(rawMsg, lower, currentUser, session);

        ChatMessage msgEntity = new ChatMessage();
        msgEntity.setSession(session);
        msgEntity.setUserMessage(truncate(rawMsg, 980));
        msgEntity.setBotReply(truncate(eval.reply(), 1980));
        msgEntity.setDetectedIntent(eval.intent());
        msgEntity.setMatchedFaqId(eval.matchedFaqId());
        msgEntity.setUnanswered(eval.unanswered());
        messageRepository.save(msgEntity);

        sessionRepository.save(session);

        ChatResponse response = new ChatResponse(
                session.getSessionKey(),
                eval.intent(),
                eval.reply(),
                eval.requiresLogin(),
                eval.unanswered(),
                eval.products(),
                DEFAULT_QUICK_REPLIES,
                eval.unanswered() ? SUPPORT_OPTIONS : List.of()
        );
        response.setEngine(eval.engine());
        return response;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getSessionHistory(String sessionKey) {
        if (sessionKey == null || sessionKey.isBlank()) {
            return List.of();
        }
        return sessionRepository.findBySessionKey(sessionKey.trim())
                .map(session -> messageRepository.findBySession_IdOrderByCreatedAtAsc(session.getId())
                        .stream()
                        .map(this::mapMessageDto)
                        .collect(Collectors.toList()))
                .orElse(List.of());
    }

    // ---------- Admin Endpoints Logic ----------

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminChatOverview() {
        List<ChatMessage> recent = messageRepository.findTop60ByOrderByCreatedAtDesc();
        List<ChatMessage> unanswered = messageRepository.findByUnansweredTrueOrderByCreatedAtDesc();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalSessions", sessionRepository.count());
        res.put("totalMessages", messageRepository.count());
        res.put("openUnansweredCount", messageRepository.countByUnansweredTrueAndResolvedByAdminFalse());
        res.put("totalFaqs", faqRepository.count());
        res.put("recentMessages", recent.stream().map(this::mapMessageDto).collect(Collectors.toList()));
        res.put("unansweredMessages", unanswered.stream().map(this::mapMessageDto).collect(Collectors.toList()));
        return res;
    }

    @Transactional
    public Map<String, Object> resolveUnansweredMessage(Long messageId, FaqRequest optionalNewFaq) {
        ChatMessage msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Chat message not found"));
        msg.setResolvedByAdmin(true);
        messageRepository.save(msg);

        Long createdFaqId = null;
        if (optionalNewFaq != null && optionalNewFaq.getAnswer() != null && !optionalNewFaq.getAnswer().isBlank()) {
            FaqRequest faqReq = new FaqRequest();
            faqReq.setQuestion(optionalNewFaq.getQuestion() != null && !optionalNewFaq.getQuestion().isBlank()
                    ? optionalNewFaq.getQuestion()
                    : msg.getUserMessage());
            faqReq.setAnswer(optionalNewFaq.getAnswer());
            faqReq.setKeywords(optionalNewFaq.getKeywords() != null && !optionalNewFaq.getKeywords().isBlank()
                    ? optionalNewFaq.getKeywords()
                    : deriveKeywords(msg.getUserMessage()));
            faqReq.setCategory(optionalNewFaq.getCategory() != null ? optionalNewFaq.getCategory() : "CUSTOM");
            faqReq.setActive(true);
            Faq created = createFaq(faqReq);
            createdFaqId = created.getId();
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "Marked as resolved");
        res.put("messageId", messageId);
        if (createdFaqId != null) {
            res.put("createdFaqId", createdFaqId);
        }
        return res;
    }

    @Transactional(readOnly = true)
    public List<Faq> getAllFaqs() {
        return faqRepository.findAllByOrderByIdAsc();
    }

    @Transactional
    public Faq createFaq(FaqRequest req) {
        validateFaqRequest(req);
        Faq faq = new Faq();
        faq.setQuestion(req.getQuestion().trim());
        faq.setAnswer(req.getAnswer().trim());
        faq.setKeywords(req.getKeywords().trim());
        faq.setCategory(req.getCategory() != null && !req.getCategory().isBlank() ? req.getCategory().trim() : "GENERAL");
        faq.setActive(req.getActive() == null || req.getActive());
        return faqRepository.save(faq);
    }

    @Transactional
    public Faq updateFaq(Long id, FaqRequest req) {
        Faq faq = faqRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("FAQ not found"));
        validateFaqRequest(req);
        faq.setQuestion(req.getQuestion().trim());
        faq.setAnswer(req.getAnswer().trim());
        faq.setKeywords(req.getKeywords().trim());
        if (req.getCategory() != null && !req.getCategory().isBlank()) {
            faq.setCategory(req.getCategory().trim());
        }
        if (req.getActive() != null) {
            faq.setActive(req.getActive());
        }
        return faqRepository.save(faq);
    }

    @Transactional
    public void deleteFaq(Long id) {
        if (!faqRepository.existsById(id)) {
            throw new IllegalArgumentException("FAQ not found");
        }
        faqRepository.deleteById(id);
    }

    // ---------- Intent, Rule Engine & Gemini Free LLM ----------

    private ChatEvaluation evaluateMessage(String rawMsg, String lower, User currentUser, ChatSession session) {
        // 1. Privacy Guard: never ask for or accept passwords / OTPs in chat
        if (containsAny(lower, "password", "secret key", "otp code", "my otp", "enter otp", "send otp here")) {
            return new ChatEvaluation(
                    "PRIVACY_GUARD",
                    "For your account security, please never enter or share your password or OTP in chat. Use the Sign In page or the secure Checkout Email OTP box instead.",
                    false, false, null, List.of(), "SHOPKART_RULES"
            );
        }

        // 2. Order Tracking Intent
        if (isOrderTrackingIntent(lower)) {
            if (currentUser == null) {
                return new ChatEvaluation(
                        "ORDER_TRACKING",
                        "Please login to track your order.",
                        true, false, null, List.of(), "SHOPKART_RULES"
                );
            }
            return handleOrderTracking(currentUser);
        }

        // 3. Product Search & Price Intent (prioritize over generic FAQ when shopping terms/price filter present)
        if (isProductSearchIntent(lower)) {
            return handleProductSearch(rawMsg, lower);
        }

        // 4. Active FAQs stored in DB (includes Return, Size Help, Payment/COD, Delivery, Support + admin-added FAQs)
        Faq matchedFaq = findBestMatchingFaq(lower);
        if (matchedFaq != null) {
            String faqIntent = matchedFaq.getCategory() != null && !matchedFaq.getCategory().isBlank()
                    ? matchedFaq.getCategory().toUpperCase(Locale.ROOT)
                    : "FAQ";
            return new ChatEvaluation(faqIntent, matchedFaq.getAnswer(), false, false, matchedFaq.getId(), List.of(), "SHOPKART_RULES");
        }

        // 5. Optional Free-Tier Gemini LLM (active only when GEMINI_API_KEY is configured)
        if (geminiChatService.isConfigured()) {
            List<ChatMessage> sessionHistory = session != null && session.getId() != null
                    ? messageRepository.findBySession_IdOrderByCreatedAtAsc(session.getId())
                    : List.of();
            List<Faq> activeFaqs = faqRepository.findByActiveTrueOrderByIdAsc();
            List<ProductResponse> sampleProducts = productRepository.findAll().stream()
                    .limit(6)
                    .map(productService::mapToProductResponse)
                    .collect(Collectors.toList());
            String orderSummary = buildBriefOrderSummary(currentUser);

            String aiReply = geminiChatService.generateReply(
                    rawMsg,
                    currentUser,
                    sessionHistory,
                    activeFaqs,
                    sampleProducts,
                    orderSummary
            );
            if (aiReply != null && !aiReply.isBlank()) {
                return new ChatEvaluation("GEMINI_AI", aiReply, false, false, null, List.of(), "GEMINI_FREE");
            }
        }

        // 6. Greeting Intent (fallback when Gemini key not set)
        if (lower.matches("^(hi|hello|hey|hii|hola|namaste|good morning|good evening|good afternoon)[!., ]*$")) {
            return new ChatEvaluation(
                    "GREETING",
                    "Welcome to ShopKart! I can help you find outfits (try 'Show shirts under 1500'), track your orders, or answer questions about sizes, returns, COD payment, and delivery.",
                    false, false, null, List.of(), "SHOPKART_RULES"
            );
        }

        // 7. Unknown Intent -> Save as unanswered & provide support options
        return new ChatEvaluation(
                "UNKNOWN",
                "I'm not sure about that yet, but I have saved your question for our support team! Meanwhile, you can use the quick buttons below or contact support@shopkart.com.",
                false, true, null, List.of(), "SHOPKART_RULES"
        );
    }

    private String buildBriefOrderSummary(User currentUser) {
        if (currentUser == null) return "";
        List<Order> orders = orderRepository.findByUser_UserIdAndStatusOrderByCreatedAtDesc(
                currentUser.getUserId(), OrderStatus.SUCCESS);
        if (orders.isEmpty()) return "No placed orders yet.";
        Order latest = orders.get(0);
        return "Order #" + latest.getOrderId() + " (" +
                (latest.getFulfillmentStatus() != null ? latest.getFulfillmentStatus() : "Placed") +
                ", Total Rs. " + latest.getTotalAmount() + ")";
    }

    private boolean isOrderTrackingIntent(String lower) {
        return containsAny(lower, "track", "order status", "my order", "my orders", "where is my", "latest order", "recent order", "ord20");
    }

    private ChatEvaluation handleOrderTracking(User user) {
        List<Order> orders = orderRepository.findByUser_UserIdAndStatusOrderByCreatedAtDesc(user.getUserId(), OrderStatus.SUCCESS);
        if (orders.isEmpty()) {
            orders = orderRepository.findByUser_UserIdOrderByCreatedAtDesc(user.getUserId());
        }
        if (orders.isEmpty()) {
            return new ChatEvaluation(
                    "ORDER_TRACKING",
                    "Hi " + user.getUsername() + ", you have not placed any orders yet. Ask me to show outfits or explore the catalog to get started!",
                    false, false, null, List.of(), "SHOPKART_RULES"
            );
        }

        Order latest = orders.get(0);
        String estDate = latest.getEstimatedDeliveryDate() != null
                ? latest.getEstimatedDeliveryDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                : "4-5 business days";
        String method = "COD".equalsIgnoreCase(latest.getPaymentMethod()) ? "Cash on Delivery (COD)" : "Online (Razorpay)";
        String payStatus = latest.getPaymentStatus() != null ? latest.getPaymentStatus() : latest.getStatus().name();
        int itemCount = latest.getOrderItems() != null ? latest.getOrderItems().size() : 0;

        String reply = String.format(
                "Latest Order %s (%s): Total Rs. %s | %d item(s) | Payment: %s (%s) | Est. Delivery: %s.",
                latest.getOrderId(),
                latest.getStatus().name(),
                latest.getTotalAmount(),
                itemCount,
                method,
                payStatus,
                estDate
        );
        return new ChatEvaluation("ORDER_TRACKING", reply, false, false, null, List.of(), "SHOPKART_RULES");
    }

    private boolean isProductSearchIntent(String lower) {
        if (containsAny(lower, "return policy", "refund", "exchange policy", "track my order", "track order",
                "size help", "size chart", "size guide", "payment", "cash on delivery", "support",
                "delivery charge", "shipping charge")) {
            return false;
        }
        boolean hasPriceFilter = MAX_PRICE_PATTERN.matcher(lower).find()
                || MIN_PRICE_PATTERN.matcher(lower).find()
                || STANDALONE_PRICE_PATTERN.matcher(lower).find();
        if (hasPriceFilter) {
            return true;
        }
        for (String term : APPAREL_TERMS) {
            if (containsWord(lower, term)) {
                return true;
            }
        }
        return containsAny(lower, "price of", "cheapest", "affordable", "browse ");
    }

    private ChatEvaluation handleProductSearch(String rawMsg, String lower) {
        BigDecimal maxPrice = extractNumber(MAX_PRICE_PATTERN, lower);
        BigDecimal minPrice = extractNumber(MIN_PRICE_PATTERN, lower);
        if (maxPrice == null && minPrice == null) {
            maxPrice = extractNumber(STANDALONE_PRICE_PATTERN, lower);
        }

        String targetCategory = detectCategoryFromText(lower);
        List<String> keywords = extractProductKeywords(lower);

        List<Product> all = productRepository.findAll();
        BigDecimal finalMax = maxPrice;
        BigDecimal finalMin = minPrice;

        List<Product> matched = all.stream()
                .filter(p -> targetCategory == null || (p.getCategory() != null && targetCategory.equalsIgnoreCase(p.getCategory().getCategoryName())))
                .filter(p -> finalMax == null || p.getPrice().compareTo(finalMax) <= 0)
                .filter(p -> finalMin == null || p.getPrice().compareTo(finalMin) >= 0)
                .map(p -> new ScoredProduct(p, scoreProductMatch(p, keywords)))
                .filter(sp -> keywords.isEmpty() || sp.score() > 0)
                .sorted(Comparator.comparingInt(ScoredProduct::score).reversed()
                        .thenComparing(sp -> sp.product().getPrice()))
                .map(ScoredProduct::product)
                .limit(6)
                .collect(Collectors.toList());

        List<ProductResponse> cards = matched.stream()
                .map(productService::mapToProductResponse)
                .collect(Collectors.toList());

        if (cards.isEmpty()) {
            String budgetHint = finalMax != null ? " under Rs. " + finalMax.stripTrailingZeros().toPlainString() : "";
            return new ChatEvaluation(
                    "PRODUCT_SEARCH",
                    "No products matched your search" + budgetHint + ". Try another category or price range like 'Show shirts under 2000' or 'Kids wear'.",
                    false, false, null, List.of(), "SHOPKART_RULES"
            );
        }

        StringBuilder reply = new StringBuilder("Found ").append(cards.size()).append(" matching product");
        if (cards.size() > 1) reply.append("s");
        if (finalMax != null) {
            reply.append(" under Rs. ").append(finalMax.stripTrailingZeros().toPlainString());
        }
        reply.append(". Tap View on any item below to see sizes and details:");

        return new ChatEvaluation("PRODUCT_SEARCH", reply.toString(), false, false, null, cards, "SHOPKART_RULES");
    }

    private Faq findBestMatchingFaq(String lower) {
        List<Faq> faqs = faqRepository.findByActiveTrueOrderByIdAsc();
        Faq bestFaq = null;
        int bestScore = 0;

        for (Faq faq : faqs) {
            int score = 0;
            String[] tokens = (faq.getKeywords() == null ? "" : faq.getKeywords()).split(",");
            for (String token : tokens) {
                String kw = token.trim().toLowerCase(Locale.ROOT);
                if (!kw.isEmpty() && containsPhraseOrWord(lower, kw)) {
                    score += kw.contains(" ") ? 3 : 2;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestFaq = faq;
            }
        }
        return bestScore > 0 ? bestFaq : null;
    }

    private String detectCategoryFromText(String lower) {
        if (containsAny(lower, "ethnic", "kurta", "saree", "lehenga", "festive", "anarkali", "sherwani")) {
            return "Ethnic Wear";
        }
        if (containsAny(lower, "kid", "kids", "child", "children")) {
            return "Kids";
        }
        if (containsAny(lower, "winter", "puffer", "parka", "trench", "overcoat", "cardigan", "coat", "sweater")) {
            return "Winter Wear";
        }
        if (containsAny(lower, "hoodie", "hoodies", "streetwear", "jogger", "joggers")) {
            return "Hoodies & Tees";
        }
        if (containsAny(lower, "women", "womens", "maxi", "blouse", "skirt", "dress", "dresses", "peplum", "tunic")) {
            return "Women";
        }
        if (containsAny(lower, "men", "mens", "chino", "chinos", "blazer", "oxford")) {
            return "Men";
        }
        return null;
    }

    private List<String> extractProductKeywords(String lower) {
        List<String> normalized = new ArrayList<>();
        String[] words = lower.replaceAll("[^a-z0-9\\s-]", " ").split("\\s+");
        for (String w : words) {
            if (w.length() < 3) continue;
            if (Set.of("show", "find", "give", "want", "buy", "need", "some", "best", "under", "below",
                    "less", "than", "with", "within", "price", "products", "product", "items", "clothes",
                    "clothing", "apparel", "please", "for", "the", "and", "are", "you", "have").contains(w)) {
                continue;
            }
            if (w.matches("\\d+")) continue;

            // Normalize common plurals so "shirts" matches "shirt", "hoodies" matches "hoodie"
            String stem = w;
            if (w.equals("hoodies")) stem = "hoodie";
            else if (w.equals("dresses")) stem = "dress";
            else if (w.equals("shirts")) stem = "shirt";
            else if (w.equals("jackets")) stem = "jacket";
            else if (w.equals("coats")) stem = "coat";
            else if (w.equals("sweaters")) stem = "sweater";
            else if (w.equals("skirts")) stem = "skirt";
            else if (w.equals("tees") || w.equals("t-shirts") || w.equals("tshirts")) stem = "tee";
            else if (w.equals("kurtas")) stem = "kurta";
            else if (w.equals("trousers")) stem = "trouser";
            else if (w.equals("kids")) stem = "kid";
            else if (w.endsWith("s") && !w.equals("jeans") && !w.equals("chinos") && w.length() > 4) {
                stem = w.substring(0, w.length() - 1);
            }

            if (Set.of("men", "mens", "women", "womens", "ethnic", "winter", "streetwear").contains(stem)) {
                // Category already handles broad section filters when present
                continue;
            }
            normalized.add(stem);
        }
        return normalized;
    }

    private BigDecimal extractNumber(Pattern pattern, String lower) {
        Matcher m = pattern.matcher(lower);
        if (m.find()) {
            try {
                return new BigDecimal(m.group(1));
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }

    private boolean containsWord(String haystack, String word) {
        return Pattern.compile("(?i)(^|\\W)" + Pattern.quote(word) + "($|\\W)").matcher(haystack).find();
    }

    private boolean containsPhraseOrWord(String haystack, String phrase) {
        if (phrase.contains(" ")) {
            return containsWord(haystack, phrase);
        }
        return containsWord(haystack, phrase);
    }

    private ChatSession resolveOrCreateSession(String requestedKey, String channel, User currentUser) {
        String cleanKey = (requestedKey != null && !requestedKey.isBlank())
                ? requestedKey.trim()
                : "chat_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        Optional<ChatSession> existingOpt = sessionRepository.findBySessionKey(cleanKey);
        if (existingOpt.isPresent()) {
            ChatSession existing = existingOpt.get();
            boolean belongsToDifferentUser = existing.getUser() != null &&
                    (currentUser == null || !existing.getUser().getUserId().equals(currentUser.getUserId()));
            if (belongsToDifferentUser) {
                cleanKey = "chat_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
                existingOpt = Optional.empty();
            }
        }

        final String finalKey = cleanKey;
        ChatSession session = existingOpt.orElseGet(() -> {
            ChatSession s = new ChatSession();
            s.setSessionKey(finalKey);
            s.setChannel(channel != null && !channel.isBlank() ? channel.trim() : "WEB");
            return s;
        });

        if (currentUser != null && session.getUser() == null) {
            session.setUser(currentUser);
        }
        return sessionRepository.save(session);
    }

    private void validateFaqRequest(FaqRequest req) {
        if (req == null || req.getQuestion() == null || req.getQuestion().trim().isEmpty()) {
            throw new IllegalArgumentException("FAQ question is required");
        }
        if (req.getAnswer() == null || req.getAnswer().trim().isEmpty()) {
            throw new IllegalArgumentException("FAQ answer is required");
        }
        if (req.getKeywords() == null || req.getKeywords().trim().isEmpty()) {
            throw new IllegalArgumentException("At least one keyword is required");
        }
    }

    private String deriveKeywords(String question) {
        if (question == null) return "support";
        String cleaned = Arrays.stream(question.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").split("\\s+"))
                .filter(w -> w.length() >= 4)
                .distinct()
                .limit(5)
                .collect(Collectors.joining(","));
        return cleaned.isEmpty() ? "support" : cleaned;
    }

    private Map<String, Object> mapMessageDto(ChatMessage m) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", m.getId());
        dto.put("sessionKey", m.getSession() != null ? m.getSession().getSessionKey() : "");
        dto.put("username", m.getSession() != null && m.getSession().getUser() != null
                ? m.getSession().getUser().getUsername()
                : "Guest");
        dto.put("userMessage", m.getUserMessage());
        dto.put("botReply", m.getBotReply());
        dto.put("detectedIntent", m.getDetectedIntent());
        dto.put("unanswered", m.isUnanswered());
        dto.put("resolvedByAdmin", m.isResolvedByAdmin());
        dto.put("createdAt", m.getCreatedAt());
        return dto;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    private int scoreProductMatch(Product p, List<String> keywords) {
        if (keywords.isEmpty()) return 1;
        String nameLower = (p.getName() != null ? p.getName() : "").toLowerCase(Locale.ROOT);
        String descLower = (p.getDescription() != null ? p.getDescription() : "").toLowerCase(Locale.ROOT);
        String catLower = (p.getCategory() != null && p.getCategory().getCategoryName() != null
                ? p.getCategory().getCategoryName() : "").toLowerCase(Locale.ROOT);

        int score = 0;
        for (String kw : keywords) {
            if (Pattern.compile("(?i)(^|\\s)" + Pattern.quote(kw) + "(?:s|es)?($|\\s)").matcher(nameLower).find()) {
                score += 10;
            } else if (nameLower.contains(kw)) {
                score += 5;
            } else if (Pattern.compile("(?i)(^|\\s)" + Pattern.quote(kw) + "(?:s|es)?($|\\s)").matcher(descLower + " " + catLower).find()) {
                score += 2;
            } else if ((descLower + " " + catLower).contains(kw)) {
                score += 1;
            }
        }
        return score;
    }

    private record ScoredProduct(Product product, int score) {}

    private record ChatEvaluation(
            String intent,
            String reply,
            boolean requiresLogin,
            boolean unanswered,
            Long matchedFaqId,
            List<ProductResponse> products,
            String engine) {}
}
