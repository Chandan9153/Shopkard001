package com.urbanthreads.ecommerce.service;

public interface EmailTransport {
    boolean isConfigured();
    void sendMail(String to, String subject, String htmlBody, byte[] pdfAttachment, String pdfFilename);
}
