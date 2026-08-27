package com.lawconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.lawconnect.server.config.BillingProperties;
import com.lawconnect.server.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/payments/mpesa")
@RequiredArgsConstructor
public class MpesaCallbackController {
    private final BillingProperties properties; private final MpesaPaymentService paymentService; private final AdvocateWalletService walletService;

    @PostMapping("/stk-callback/{token}") public ResponseEntity<Map<String,Object>> stk(@PathVariable String token, @RequestBody JsonNode body) {
        verify(token); paymentService.processStkCallback(body); return ResponseEntity.ok(Map.of("ResultCode", 0, "ResultDesc", "Accepted"));
    }
    @PostMapping("/b2c-result/{token}") public ResponseEntity<Map<String,Object>> result(@PathVariable String token, @RequestBody JsonNode body) {
        verify(token); walletService.processB2cResult(body); return ResponseEntity.ok(Map.of("ResultCode", 0, "ResultDesc", "Accepted"));
    }
    @PostMapping("/b2c-timeout/{token}") public ResponseEntity<Map<String,Object>> timeout(@PathVariable String token, @RequestBody JsonNode body) {
        verify(token); walletService.processB2cTimeout(body); return ResponseEntity.ok(Map.of("ResultCode", 0, "ResultDesc", "Accepted"));
    }
    private void verify(String token) {
        if (!properties.isMpesaEnabled() || !MessageDigest.isEqual(properties.getCallbackToken().getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new com.lawconnect.server.exception.DomainException("NOT_FOUND", "Not found", HttpStatus.NOT_FOUND);
    }
}
