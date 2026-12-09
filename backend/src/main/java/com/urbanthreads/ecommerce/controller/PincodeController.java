package com.urbanthreads.ecommerce.controller;

import com.urbanthreads.ecommerce.dto.PincodeLookupResponse;
import com.urbanthreads.ecommerce.service.PincodeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pincode")
public class PincodeController {

    private final PincodeService pincodeService;

    public PincodeController(PincodeService pincodeService) {
        this.pincodeService = pincodeService;
    }

    @GetMapping("/{pinCode}")
    public ResponseEntity<PincodeLookupResponse> lookupPincode(@PathVariable String pinCode) {
        PincodeLookupResponse response = pincodeService.lookup(pinCode);
        if ("INVALID".equals(response.getStatus())) {
            boolean formatInvalid = pinCode == null || !pinCode.trim().matches("\\d{6}");
            return ResponseEntity.status(formatInvalid ? HttpStatus.BAD_REQUEST : HttpStatus.NOT_FOUND).body(response);
        }
        if ("UNAVAILABLE".equals(response.getStatus())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        }
        return ResponseEntity.ok(response);
    }
}
