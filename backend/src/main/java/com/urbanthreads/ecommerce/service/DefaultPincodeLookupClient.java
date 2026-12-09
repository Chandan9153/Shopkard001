package com.urbanthreads.ecommerce.service;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class DefaultPincodeLookupClient implements PincodeLookupClient {

    private static final String INDIA_POST_URL = "https://api.postalpincode.in/pincode/";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    @Override
    public String fetchPinJson(String pinCode) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(INDIA_POST_URL + pinCode))
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .header("User-Agent", "ShopKart-App/1.0")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("PIN lookup API returned HTTP " + response.statusCode());
        }
        return response.body();
    }
}
