package com.urbanthreads.ecommerce.service;

public interface PincodeLookupClient {
    String fetchPinJson(String pinCode) throws Exception;
}
