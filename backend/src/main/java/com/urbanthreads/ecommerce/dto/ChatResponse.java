package com.urbanthreads.ecommerce.dto;

import java.util.List;

public class ChatResponse {
    private String sessionKey;
    private String intent;
    private String reply;
    private boolean requiresLogin;
    private boolean unanswered;
    private List<ProductResponse> products;
    private List<String> quickReplies;
    private List<String> supportOptions;
    private String engine;

    public ChatResponse() {}

    public ChatResponse(String sessionKey, String intent, String reply, boolean requiresLogin,
                        boolean unanswered, List<ProductResponse> products,
                        List<String> quickReplies, List<String> supportOptions) {
        this.sessionKey = sessionKey;
        this.intent = intent;
        this.reply = reply;
        this.requiresLogin = requiresLogin;
        this.unanswered = unanswered;
        this.products = products;
        this.quickReplies = quickReplies;
        this.supportOptions = supportOptions;
    }

    public String getSessionKey() { return sessionKey; }
    public void setSessionKey(String sessionKey) { this.sessionKey = sessionKey; }

    public String getIntent() { return intent; }
    public void setIntent(String intent) { this.intent = intent; }

    public String getReply() { return reply; }
    public void setReply(String reply) { this.reply = reply; }

    public boolean isRequiresLogin() { return requiresLogin; }
    public void setRequiresLogin(boolean requiresLogin) { this.requiresLogin = requiresLogin; }

    public boolean isUnanswered() { return unanswered; }
    public void setUnanswered(boolean unanswered) { this.unanswered = unanswered; }

    public List<ProductResponse> getProducts() { return products; }
    public void setProducts(List<ProductResponse> products) { this.products = products; }

    public List<String> getQuickReplies() { return quickReplies; }
    public void setQuickReplies(List<String> quickReplies) { this.quickReplies = quickReplies; }

    public List<String> getSupportOptions() { return supportOptions; }
    public void setSupportOptions(List<String> supportOptions) { this.supportOptions = supportOptions; }

    public String getEngine() { return engine; }
    public void setEngine(String engine) { this.engine = engine; }
}
