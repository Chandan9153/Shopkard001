package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.ProductResponse;
import com.urbanthreads.ecommerce.entity.ChatMessage;
import com.urbanthreads.ecommerce.entity.Faq;
import com.urbanthreads.ecommerce.entity.User;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class GeminiChatService {

    private static final Logger log = LoggerFactory.getLogger(GeminiChatService.class);
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

    private final String apiKey;
    private final String model;
    private final HttpClient httpClient;

    public GeminiChatService(
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-2.0-flash}") String model) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.trim().isEmpty()) ? "gemini-2.0-flash" : model.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public String getModelName() {
        return model;
    }

    public String generateReply(String userMessage,
                                User currentUser,
                                List<ChatMessage> sessionHistory,
                                List<Faq> activeFaqs,
                                List<ProductResponse> candidateProducts,
                                String latestOrderSummary) {
        if (!isConfigured()) {
            return null;
        }

        try {
            String faqBlock = activeFaqs.stream()
                    .limit(12)
                    .map(f -> "- " + f.getQuestion() + ": " + f.getAnswer())
                    .collect(Collectors.joining("\n"));

            String prodBlock = candidateProducts.stream()
                    .limit(6)
                    .map(p -> String.format("- %s (%s) | Rs. %s | Stock: %d",
                            p.getName(),
                            p.getCategoryName() != null ? p.getCategoryName() : "Apparel",
                            p.getPrice(),
                            p.getStock() != null ? p.getStock() : 0))
                    .collect(Collectors.joining("\n"));

            StringBuilder systemPrompt = new StringBuilder();
            systemPrompt.append("You are the ShopKart (Shivanya Style) Shopping Assistant.\n");
            systemPrompt.append("Rules:\n");
            systemPrompt.append("1. Be concise, warm, helpful, and reply in clear natural language (under 80 words).\n");
            systemPrompt.append("2. Use ONLY real store data provided below. Never invent prices, fake orders, or discounts.\n");
            systemPrompt.append("3. NEVER ask for passwords, OTPs, payment secrets, or card PINs.\n");
            systemPrompt.append("4. User state: ").append(currentUser != null
                    ? ("Signed in as " + currentUser.getUsername())
                    : "Guest visitor (not signed in)").append(".\n");
            if (latestOrderSummary != null && !latestOrderSummary.isBlank()) {
                systemPrompt.append("Latest Order: ").append(latestOrderSummary).append("\n");
            }
            if (!faqBlock.isEmpty()) {
                systemPrompt.append("\nStore Policies & FAQs:\n").append(faqBlock).append("\n");
            }
            if (!prodBlock.isEmpty()) {
                systemPrompt.append("\nRelevant Catalog Items:\n").append(prodBlock).append("\n");
            }

            JSONArray contents = new JSONArray();
            if (sessionHistory != null && !sessionHistory.isEmpty()) {
                int start = Math.max(0, sessionHistory.size() - 6);
                for (int i = start; i < sessionHistory.size(); i++) {
                    ChatMessage past = sessionHistory.get(i);
                    contents.put(buildContentPart("user", past.getUserMessage()));
                    contents.put(buildContentPart("model", past.getBotReply()));
                }
            }
            contents.put(buildContentPart("user", userMessage));

            JSONObject body = new JSONObject();
            body.put("system_instruction", new JSONObject()
                    .put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt.toString()))));
            body.put("contents", contents);
            body.put("generationConfig", new JSONObject()
                    .put("temperature", 0.5)
                    .put("maxOutputTokens", 220));

            String endpoint = GEMINI_BASE_URL + model + ":generateContent";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(12))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Gemini free API returned status {} - falling back to rule assistant", response.statusCode());
                return null;
            }

            JSONObject json = new JSONObject(response.body());
            JSONArray candidates = json.optJSONArray("candidates");
            if (candidates == null || candidates.isEmpty()) {
                return null;
            }
            JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
            if (content == null) {
                return null;
            }
            JSONArray parts = content.optJSONArray("parts");
            if (parts == null || parts.isEmpty()) {
                return null;
            }
            String reply = parts.getJSONObject(0).optString("text", "").trim();
            return reply.isEmpty() ? null : reply;
        } catch (Exception ex) {
            log.warn("Gemini chat fallback triggered ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
            return null;
        }
    }

    private JSONObject buildContentPart(String role, String text) {
        return new JSONObject()
                .put("role", role)
                .put("parts", new JSONArray().put(new JSONObject().put("text", text != null ? text : "")));
    }
}
