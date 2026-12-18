package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.entity.CheckoutOtp;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.CheckoutOtpRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class OtpService {

    public static final int OTP_EXPIRY_MINUTES = 5;
    public static final int MAX_ATTEMPTS = 3;
    public static final int RESEND_COOLDOWN_SECONDS = 30;
    public static final int RATE_LIMIT_WINDOW_MINUTES = 15;
    public static final int MAX_SENDS_PER_WINDOW = 5;

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final CheckoutOtpRepository otpRepository;
    private final AuthService authService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    public OtpService(CheckoutOtpRepository otpRepository,
                      AuthService authService,
                      EmailService emailService,
                      PasswordEncoder passwordEncoder) {
        this.otpRepository = otpRepository;
        this.authService = authService;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStatus(String username, String requestedEmail) {
        User user = authService.getUserByUsername(username);
        String email = resolveTargetEmail(requestedEmail, user);
        boolean configured = emailService.isConfigured();

        boolean verified = false;
        long resendWaitSeconds = 0;
        if (!email.isEmpty()) {
            Optional<CheckoutOtp> activeOpt = otpRepository
                    .findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(user.getUserId(), email);
            if (activeOpt.isPresent()) {
                CheckoutOtp active = activeOpt.get();
                LocalDateTime now = LocalDateTime.now();
                verified = active.isVerified() && now.isBefore(active.getExpiresAt());
                long elapsed = Duration.between(active.getLastSentAt(), now).getSeconds();
                if (elapsed < RESEND_COOLDOWN_SECONDS) {
                    resendWaitSeconds = RESEND_COOLDOWN_SECONDS - elapsed;
                }
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("emailConfigured", configured);
        res.put("email", email);
        res.put("verified", verified);
        res.put("resendWaitSeconds", resendWaitSeconds);
        if (configured && emailService.isLocalDevInbox()) {
            res.put("localInboxUrl", "http://localhost:8025");
        }
        if (!configured) {
            res.put("setupMessage", "Email service setup pending: configure EMAIL_HOST, EMAIL_PORT, EMAIL_USER, EMAIL_PASS or EMAIL_API_KEY, and EMAIL_FROM.");
        }
        return res;
    }

    @Transactional
    public Map<String, Object> sendOtp(String username, String requestedEmail) {
        if (!emailService.isConfigured()) {
            throw new EmailSetupPendingException(
                    "Email service setup pending. Configure EMAIL_HOST, EMAIL_PORT, EMAIL_USER, EMAIL_PASS or EMAIL_API_KEY, and EMAIL_FROM.");
        }

        User user = authService.getUserByUsername(username);
        String email = normalizeAndValidateEmail(requestedEmail, user);
        LocalDateTime now = LocalDateTime.now();

        // Check 30-second resend cooldown for this user + email
        Optional<CheckoutOtp> latestOpt = otpRepository
                .findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(user.getUserId(), email);
        if (latestOpt.isPresent()) {
            CheckoutOtp latest = latestOpt.get();
            long secondsSinceLastSend = Duration.between(latest.getLastSentAt(), now).getSeconds();
            if (secondsSinceLastSend < RESEND_COOLDOWN_SECONDS) {
                long wait = RESEND_COOLDOWN_SECONDS - secondsSinceLastSend;
                throw new OtpRuleException("Please wait to resend (" + wait + "s remaining)", 429, wait);
            }
        }

        // Per-email rate limit (max 5 sends in 15 minutes)
        long recentCount = otpRepository.countByEmailAndCreatedAtAfter(
                email, now.minusMinutes(RATE_LIMIT_WINDOW_MINUTES));
        if (recentCount >= MAX_SENDS_PER_WINDOW) {
            throw new OtpRuleException("Too many OTP requests for this email. Please wait 15 minutes.", 429, 0);
        }

        // Invalidate any previous unused OTP for this user + email
        latestOpt.ifPresent(prev -> {
            prev.setUsed(true);
            otpRepository.save(prev);
        });

        // Generate 6-digit OTP, store ONLY BCrypt hash in DB, never return or log plain OTP
        String plainOtp = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        String hash = passwordEncoder.encode(plainOtp);

        CheckoutOtp entity = new CheckoutOtp(
                user.getUserId(),
                email,
                hash,
                now,
                now.plusMinutes(OTP_EXPIRY_MINUTES)
        );
        otpRepository.save(entity);

        // Deliver OTP via email (do not fake success if send throws)
        emailService.sendOtpEmail(email, plainOtp);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "OTP sent");
        res.put("email", email);
        res.put("expiresInSeconds", OTP_EXPIRY_MINUTES * 60);
        res.put("resendAfterSeconds", RESEND_COOLDOWN_SECONDS);
        if (emailService.isLocalDevInbox()) {
            res.put("localInboxUrl", "http://localhost:8025");
        }
        return res;
    }

    @Transactional(noRollbackFor = OtpRuleException.class)
    public Map<String, Object> verifyOtp(String username, String requestedEmail, String rawOtp) {
        User user = authService.getUserByUsername(username);
        String email = normalizeAndValidateEmail(requestedEmail, user);

        if (rawOtp == null || !rawOtp.trim().matches("\\d{6}")) {
            throw new OtpRuleException("Wrong OTP", 400, 0);
        }

        CheckoutOtp otpEntity = otpRepository
                .findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(user.getUserId(), email)
                .orElseThrow(() -> new OtpRuleException("Please send an OTP first", 400, 0));

        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(otpEntity.getExpiresAt())) {
            throw new OtpRuleException("OTP expired", 400, 0);
        }

        if (otpEntity.getAttempts() >= MAX_ATTEMPTS) {
            throw new OtpRuleException("Maximum attempts reached. Please resend a new OTP.", 400, 0);
        }

        if (!passwordEncoder.matches(rawOtp.trim(), otpEntity.getOtpHash())) {
            int nextAttempts = otpEntity.getAttempts() + 1;
            otpEntity.setAttempts(nextAttempts);
            otpRepository.save(otpEntity);

            if (nextAttempts >= MAX_ATTEMPTS) {
                throw new OtpRuleException("Wrong OTP. Maximum attempts reached, please resend a new OTP.", 400, 0);
            }
            throw new OtpRuleException("Wrong OTP", 400, 0);
        }

        otpEntity.setVerified(true);
        otpRepository.save(otpEntity);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("verified", true);
        res.put("message", "OTP verified");
        res.put("email", email);
        return res;
    }

    @Transactional(readOnly = true)
    public String requireVerifiedOtp(Long userId, String requestedEmail, User user) {
        String email = normalizeAndValidateEmail(requestedEmail, user);
        CheckoutOtp otpEntity = otpRepository
                .findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(userId, email)
                .orElseThrow(() -> new IllegalArgumentException("Please verify your email with OTP before placing the order"));

        if (LocalDateTime.now().isAfter(otpEntity.getExpiresAt())) {
            throw new IllegalArgumentException("OTP expired. Please verify a new OTP before placing the order.");
        }
        if (!otpEntity.isVerified()) {
            throw new IllegalArgumentException("Please verify your email with OTP before placing the order");
        }
        return email;
    }

    @Transactional
    public void consumeVerifiedOtp(Long userId, String email) {
        otpRepository.findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(userId, email.trim().toLowerCase())
                .ifPresent(otp -> {
                    if (otp.isVerified()) {
                        otp.setUsed(true);
                        otpRepository.save(otp);
                    }
                });
    }

    @Transactional
    public Map<String, Object> sendPasswordResetOtp(String identifier) {
        if (!emailService.isConfigured()) {
            throw new EmailSetupPendingException(
                    "Email service setup pending. Configure EMAIL_HOST, EMAIL_PORT, EMAIL_USER, EMAIL_PASS or EMAIL_API_KEY, and EMAIL_FROM.");
        }
        User user = authService.getUserByIdentifierOrThrow(identifier);
        String email = user.getEmail().trim().toLowerCase();
        String key = "reset:" + email;
        LocalDateTime now = LocalDateTime.now();

        Optional<CheckoutOtp> latestOpt = otpRepository
                .findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(user.getUserId(), key);
        if (latestOpt.isPresent()) {
            long secondsSinceLast = Duration.between(latestOpt.get().getLastSentAt(), now).getSeconds();
            if (secondsSinceLast < RESEND_COOLDOWN_SECONDS) {
                long wait = RESEND_COOLDOWN_SECONDS - secondsSinceLast;
                throw new OtpRuleException("Please wait to resend (" + wait + "s remaining)", 429, wait);
            }
        }

        latestOpt.ifPresent(prev -> {
            prev.setUsed(true);
            otpRepository.save(prev);
        });

        String plainOtp = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        String hash = passwordEncoder.encode(plainOtp);
        CheckoutOtp entity = new CheckoutOtp(user.getUserId(), key, hash, now, now.plusMinutes(OTP_EXPIRY_MINUTES));
        otpRepository.save(entity);

        emailService.sendPasswordResetOtpEmail(email, plainOtp);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "Reset OTP sent to " + maskEmailAddress(email));
        res.put("expiresInSeconds", OTP_EXPIRY_MINUTES * 60);
        res.put("resendAfterSeconds", RESEND_COOLDOWN_SECONDS);
        if (emailService.isLocalDevInbox()) {
            res.put("localInboxUrl", "http://localhost:8025");
        }
        return res;
    }

    @Transactional(noRollbackFor = OtpRuleException.class)
    public void verifyPasswordResetOtpAndResetPassword(String identifier, String rawOtp, String newPassword) {
        if (rawOtp == null || !rawOtp.trim().matches("\\d{6}")) {
            throw new OtpRuleException("Wrong OTP", 400, 0);
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must have at least 6 characters");
        }
        User user = authService.getUserByIdentifierOrThrow(identifier);
        String key = "reset:" + user.getEmail().trim().toLowerCase();

        CheckoutOtp otpEntity = otpRepository
                .findTopByUserIdAndEmailAndUsedFalseOrderByCreatedAtDesc(user.getUserId(), key)
                .orElseThrow(() -> new OtpRuleException("Please request a reset OTP first", 400, 0));

        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(otpEntity.getExpiresAt())) {
            throw new OtpRuleException("OTP expired", 400, 0);
        }
        if (otpEntity.getAttempts() >= MAX_ATTEMPTS) {
            throw new OtpRuleException("Maximum attempts reached. Please resend a new OTP.", 400, 0);
        }
        if (!passwordEncoder.matches(rawOtp.trim(), otpEntity.getOtpHash())) {
            int next = otpEntity.getAttempts() + 1;
            otpEntity.setAttempts(next);
            otpRepository.save(otpEntity);
            if (next >= MAX_ATTEMPTS) {
                throw new OtpRuleException("Wrong OTP. Maximum attempts reached, please resend a new OTP.", 400, 0);
            }
            throw new OtpRuleException("Wrong OTP", 400, 0);
        }

        otpEntity.setVerified(true);
        otpEntity.setUsed(true);
        otpRepository.save(otpEntity);
        authService.updatePasswordForUser(user, newPassword);
    }

    private String maskEmailAddress(String email) {
        int at = email.indexOf('@');
        if (at <= 1) return "***" + email.substring(Math.max(0, at));
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String resolveTargetEmail(String requestedEmail, User user) {
        String candidate = (requestedEmail != null && !requestedEmail.trim().isEmpty())
                ? requestedEmail.trim().toLowerCase()
                : (user.getEmail() != null ? user.getEmail().trim().toLowerCase() : "");
        return candidate;
    }

    private String normalizeAndValidateEmail(String requestedEmail, User user) {
        String email = resolveTargetEmail(requestedEmail, user);
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address");
        }
        return email;
    }

    public static class EmailSetupPendingException extends RuntimeException {
        public EmailSetupPendingException(String message) {
            super(message);
        }
    }

    public static class OtpRuleException extends RuntimeException {
        private final int statusCode;
        private final long retryAfterSeconds;

        public OtpRuleException(String message, int statusCode, long retryAfterSeconds) {
            super(message);
            this.statusCode = statusCode;
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public int getStatusCode() { return statusCode; }
        public long getRetryAfterSeconds() { return retryAfterSeconds; }
    }
}
