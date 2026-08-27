package com.lawconnect.server.controller;

import com.lawconnect.server.dto.*;
import com.lawconnect.server.service.AdvocateWalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADVOCATE')")
public class AdvocateWalletController {
    private final AdvocateWalletService service;
    @GetMapping("/advocate/wallet") public AdvocateBalanceResponse balance(Principal principal) { return service.balance(principal.getName()); }
    @GetMapping("/advocate/wallet/ledger") public List<LedgerEntryResponse> ledger(Principal principal) { return service.ledger(principal.getName()); }
    @GetMapping("/advocate/payouts") public List<AdvocatePayoutResponse> payouts(Principal principal) { return service.payouts(principal.getName()); }
    @GetMapping("/advocate/payouts/quote") public PayoutQuoteResponse quote(Principal principal, @RequestParam BigDecimal amount) { return service.quote(principal.getName(), amount); }
    @PostMapping("/advocate/payouts") public ResponseEntity<AdvocatePayoutResponse> request(Principal principal,
            @RequestHeader("Idempotency-Key") String key, @RequestBody @Valid CreatePayoutRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(service.requestPayout(principal.getName(), key, request));
    }
}
