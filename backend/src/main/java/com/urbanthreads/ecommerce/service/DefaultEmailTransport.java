package com.urbanthreads.ecommerce.service;

import jakarta.mail.internet.MimeMessage;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.*;

@Component
public class DefaultEmailTransport implements EmailTransport {

    private static final String RESEND_API_URL = "https://api.resend.com/emails";

    @Value("${app.email.host:}")
    private String host;

    @Value("${app.email.port:}")
    private String portStr;

    @Value("${app.email.user:}")
    private String user;

    @Value("${app.email.pass:}")
    private String pass;

    @Value("${app.email.api-key:}")
    private String apiKey;

    @Value("${app.email.from:}")
    private String from;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public boolean isSmtpConfigured() {
        Map<String, String> env = loadDotEnv();
        String rHost = resolve("EMAIL_HOST", host, env);
        String rUser = resolve("EMAIL_USER", user, env);
        String rPass = resolve("EMAIL_PASS", pass, env);
        String rFrom = effectiveFrom(env, rUser);
        return notBlank(rHost) && notBlank(rUser) && notBlank(rPass) && notBlank(rFrom);
    }

    public boolean isApiConfigured() {
        Map<String, String> env = loadDotEnv();
        String rApiKey = resolve("EMAIL_API_KEY", apiKey, env);
        String rUser = resolve("EMAIL_USER", user, env);
        String rFrom = effectiveFrom(env, rUser);
        return notBlank(rApiKey) && notBlank(rFrom);
    }

    @Override
    public boolean isConfigured() {
        return isSmtpConfigured() || isApiConfigured();
    }

    public boolean isLocalDevInbox() {
        Map<String, String> env = loadDotEnv();
        String rHost = resolve("EMAIL_HOST", host, env);
        return isSmtpConfigured() && notBlank(rHost) && isLoopbackHost(rHost.trim());
    }

    @Override
    public void sendMail(String to, String subject, String htmlBody, byte[] pdfAttachment, String pdfFilename) {
        Map<String, String> env = loadDotEnv();
        String rHost = resolve("EMAIL_HOST", host, env);
        String rPort = resolve("EMAIL_PORT", portStr, env);
        String rUser = resolve("EMAIL_USER", user, env);
        String rPass = resolve("EMAIL_PASS", pass, env);
        String rApiKey = resolve("EMAIL_API_KEY", apiKey, env);
        String rFrom = effectiveFrom(env, rUser);

        boolean smtpReady = notBlank(rHost) && notBlank(rUser) && notBlank(rPass) && notBlank(rFrom);
        boolean apiReady = notBlank(rApiKey) && notBlank(rFrom);

        if (!smtpReady && !apiReady) {
            throw new IllegalStateException("Email service is not configured (setup pending)");
        }
        if (smtpReady) {
            sendViaSmtp(rHost, rPort, rUser, rPass, rFrom, to, subject, htmlBody, pdfAttachment, pdfFilename);
        } else {
            sendViaHttpApi(rApiKey, rFrom, to, subject, htmlBody, pdfAttachment, pdfFilename);
        }
    }

    private void sendViaSmtp(String rHost, String rPort, String rUser, String rPass, String rFrom,
                             String to, String subject, String htmlBody, byte[] pdfAttachment, String pdfFilename) {
        String normalizedHost = rHost.trim();
        String effectivePass = normalizeSmtpPassword(normalizedHost, rPass);
        try {
            int port = parsePort(rPort);
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost(normalizedHost);
            sender.setPort(port);
            sender.setUsername(rUser.trim());
            sender.setPassword(effectivePass);
            sender.setDefaultEncoding("UTF-8");

            Properties props = sender.getJavaMailProperties();
            props.put("mail.transport.protocol", "smtp");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "10000");
            props.put("mail.smtp.writetimeout", "10000");
            if (port == 465) {
                props.put("mail.smtp.ssl.enable", "true");
                props.put("mail.smtp.ssl.trust", normalizedHost);
            } else if (!isLoopbackHost(normalizedHost)) {
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.starttls.required", "true");
                props.put("mail.smtp.ssl.trust", normalizedHost);
            }

            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, pdfAttachment != null, "UTF-8");
            helper.setFrom(rFrom);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            if (pdfAttachment != null && pdfFilename != null) {
                helper.addAttachment(pdfFilename, new ByteArrayResource(pdfAttachment), "application/pdf");
            }

            sender.send(message);
        } catch (Exception ex) {
            throw new RuntimeException(sanitizeMessage(ex.getMessage(), rPass, effectivePass, rApiKeySafe(rPass)));
        }
    }

    private String rApiKeySafe(String unused) {
        return null;
    }

    private void sendViaHttpApi(String rApiKey, String rFrom,
                                String to, String subject, String htmlBody, byte[] pdfAttachment, String pdfFilename) {
        try {
            JSONObject body = new JSONObject();
            body.put("from", rFrom);
            body.put("to", new JSONArray().put(to));
            body.put("subject", subject);
            body.put("html", htmlBody);

            if (pdfAttachment != null && pdfFilename != null) {
                JSONObject att = new JSONObject();
                att.put("filename", pdfFilename);
                att.put("content", Base64.getEncoder().encodeToString(pdfAttachment));
                body.put("attachments", new JSONArray().put(att));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(RESEND_API_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + rApiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("Email API returned HTTP " + response.statusCode());
            }
        } catch (Exception ex) {
            throw new RuntimeException(sanitizeMessage(ex.getMessage(), rApiKey, null, null));
        }
    }

    private String effectiveFrom(Map<String, String> env, String resolvedUser) {
        String rFrom = resolve("EMAIL_FROM", from, env);
        return notBlank(rFrom) ? rFrom.trim() : (notBlank(resolvedUser) ? resolvedUser.trim() : "");
    }

    private String resolve(String envKey, String injectedValue, Map<String, String> dotEnv) {
        if (notBlank(injectedValue)) {
            return stripMatchingQuotes(injectedValue.trim());
        }
        String sys = System.getenv(envKey);
        if (notBlank(sys)) {
            return stripMatchingQuotes(sys.trim());
        }
        String fromFile = dotEnv.get(envKey);
        return notBlank(fromFile) ? fromFile : "";
    }

    static Map<String, String> loadDotEnv() {
        List<Path> candidates = Arrays.asList(
                Paths.get(".env"),
                Paths.get("..", ".env"),
                Paths.get("backend", ".env")
        );
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return parseDotEnvFile(p);
            }
        }
        return Collections.emptyMap();
    }

    public static Map<String, String> parseDotEnvFile(Path path) {
        Map<String, String> result = new LinkedHashMap<>();
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                if (rawLine == null) continue;
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.startsWith("export ")) {
                    line = line.substring(7).trim();
                }
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String key = line.substring(0, eq).trim();
                String val = line.substring(eq + 1).trim();
                val = stripInlineCommentOutsideQuotes(val);
                val = stripMatchingQuotes(val);
                if (!key.isEmpty() && !val.isEmpty()) {
                    result.put(key, val);
                }
            }
        } catch (IOException ignored) {
        }
        return result;
    }

    private static String stripInlineCommentOutsideQuotes(String val) {
        if (val.isEmpty()) return val;
        char first = val.charAt(0);
        if (first == '"' || first == '\'') {
            int closing = val.indexOf(first, 1);
            if (closing > 0) {
                return val.substring(0, closing + 1).trim();
            }
            return val;
        }
        int hash = val.indexOf(" #");
        return hash >= 0 ? val.substring(0, hash).trim() : val;
    }

    private static String stripMatchingQuotes(String val) {
        if (val == null || val.length() < 2) return val;
        char first = val.charAt(0);
        char last = val.charAt(val.length() - 1);
        if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
            return val.substring(1, val.length() - 1).trim();
        }
        return val;
    }

    private static String normalizeSmtpPassword(String host, String rawPass) {
        if (rawPass == null) return "";
        if ("smtp.gmail.com".equalsIgnoreCase(host)) {
            String compact = rawPass.replaceAll("\\s+", "");
            if (compact.length() == 16 && rawPass.trim().contains(" ")) {
                return compact;
            }
        }
        return rawPass;
    }

    private int parsePort(String rPort) {
        if (!notBlank(rPort)) return 587;
        try {
            int p = Integer.parseInt(rPort.trim());
            return p > 0 ? p : 587;
        } catch (NumberFormatException e) {
            return 587;
        }
    }

    private static boolean isLoopbackHost(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "::1".equals(host);
    }

    private boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private String sanitizeMessage(String raw, String secret1, String secret2, String secret3) {
        if (raw == null || raw.isBlank()) return "SMTP or Email API send failure";
        String clean = raw;
        for (String sec : new String[]{secret1, secret2, secret3, pass, apiKey}) {
            if (notBlank(sec)) {
                clean = clean.replace(sec, "***");
            }
        }
        return clean.length() > 350 ? clean.substring(0, 350) : clean;
    }
}
