package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.PincodeLookupResponse;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PincodeService {

    private static final Logger log = LoggerFactory.getLogger(PincodeService.class);
    private static final long CACHE_TTL_SECONDS = 24 * 60 * 60;
    public static final String INVALID_PIN_MESSAGE = "Invalid PIN code. Please check and try again.";

    private final PincodeLookupClient lookupClient;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public PincodeService(PincodeLookupClient lookupClient) {
        this.lookupClient = lookupClient;
    }

    public PincodeLookupResponse lookup(String rawPinCode) {
        String pin = rawPinCode == null ? "" : rawPinCode.trim();
        if (!pin.matches("\\d{6}")) {
            return new PincodeLookupResponse(
                    pin, "INVALID", INVALID_PIN_MESSAGE,
                    "", "", "India", List.of(), false, false
            );
        }

        CacheEntry existing = cache.get(pin);
        if (existing != null && Instant.now().isBefore(existing.expiresAt())) {
            PincodeLookupResponse cachedResp = existing.response();
            return new PincodeLookupResponse(
                    cachedResp.getPinCode(),
                    cachedResp.getStatus(),
                    cachedResp.getMessage(),
                    cachedResp.getDistrict(),
                    cachedResp.getState(),
                    cachedResp.getCountry(),
                    cachedResp.getAreas(),
                    true,
                    cachedResp.isFallbackManual()
            );
        }

        try {
            String rawJson = lookupClient.fetchPinJson(pin);
            PincodeLookupResponse parsed = parseIndiaPostResponse(pin, rawJson);
            cache.put(pin, new CacheEntry(parsed, Instant.now().plusSeconds(CACHE_TTL_SECONDS)));
            return parsed;
        } catch (Exception ex) {
            log.warn("PIN lookup service unavailable for {}: {}", pin, ex.getMessage());
            return new PincodeLookupResponse(
                    pin,
                    "UNAVAILABLE",
                    "PIN lookup is temporarily unavailable. Please enter district and state manually.",
                    "",
                    "",
                    "India",
                    List.of(),
                    false,
                    true
            );
        }
    }

    public void clearCache() {
        cache.clear();
    }

    private PincodeLookupResponse parseIndiaPostResponse(String pin, String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new IllegalStateException("Empty PIN lookup response");
        }
        JSONArray outer = new JSONArray(rawJson);
        if (outer.isEmpty()) {
            return invalidResponse(pin);
        }

        JSONObject first = outer.getJSONObject(0);
        String apiStatus = first.optString("Status", "");
        JSONArray postOffices = first.optJSONArray("PostOffice");

        if (!"Success".equalsIgnoreCase(apiStatus) || postOffices == null || postOffices.isEmpty()) {
            return invalidResponse(pin);
        }

        Set<String> uniqueAreas = new LinkedHashSet<>();
        String rawDistrict = "";
        String block = "";
        String division = "";
        String state = "";
        String country = "India";

        for (int i = 0; i < postOffices.length(); i++) {
            JSONObject po = postOffices.getJSONObject(i);
            String name = po.optString("Name", "").trim();
            if (!name.isEmpty()) {
                uniqueAreas.add(name);
            }
            if (rawDistrict.isEmpty()) rawDistrict = po.optString("District", "").trim();
            if (block.isEmpty()) block = po.optString("Block", "").trim();
            if (division.isEmpty()) division = po.optString("Division", "").trim();
            if (state.isEmpty()) state = po.optString("State", "").trim();
            String poCountry = po.optString("Country", "").trim();
            if (!poCountry.isEmpty()) country = poCountry;
        }

        String normalizedDistrict = normalizeCityOrDistrict(rawDistrict, block, division);
        List<String> areas = new ArrayList<>(uniqueAreas);

        return new PincodeLookupResponse(
                pin,
                "SUCCESS",
                "Location found",
                normalizedDistrict,
                state,
                country,
                areas,
                false,
                false
        );
    }

    private PincodeLookupResponse invalidResponse(String pin) {
        return new PincodeLookupResponse(
                pin,
                "INVALID",
                INVALID_PIN_MESSAGE,
                "",
                "",
                "India",
                List.of(),
                false,
                false
        );
    }

    private String normalizeCityOrDistrict(String rawDistrict, String block, String division) {
        String d = rawDistrict == null ? "" : rawDistrict.trim();
        String b = block == null ? "" : block.trim();
        String div = division == null ? "" : division.trim();

        if (b.equalsIgnoreCase("New Delhi") || div.toLowerCase().contains("new delhi")) {
            return "New Delhi";
        }
        if (d.equalsIgnoreCase("Bangalore") || d.equalsIgnoreCase("Bangalore Urban")) {
            return "Bengaluru";
        }
        if (d.equalsIgnoreCase("Bombay")) return "Mumbai";
        if (d.equalsIgnoreCase("Calcutta")) return "Kolkata";
        if (d.equalsIgnoreCase("Madras")) return "Chennai";
        if (d.equalsIgnoreCase("Gurgaon")) return "Gurugram";
        if (d.equalsIgnoreCase("Allahabad")) return "Prayagraj";
        return d.isEmpty() ? b : d;
    }

    private record CacheEntry(PincodeLookupResponse response, Instant expiresAt) {}
}
