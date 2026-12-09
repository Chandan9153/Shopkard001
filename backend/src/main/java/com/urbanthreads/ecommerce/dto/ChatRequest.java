package com.urbanthreads.ecommerce.dto;

public class ChatRequest {
    private String message;
    private String sessionKey;
    private String channel;

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getSessionKey() { return sessionKey; }
    public void setSessionKey(String sessionKey) { this.sessionKey = sessionKey; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}
