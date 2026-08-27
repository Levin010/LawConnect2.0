package com.lawconnect.server.controller;

import com.lawconnect.server.dto.*;
import com.lawconnect.server.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class BillingController {
    private final BillingService billingService; private final MpesaPaymentService paymentService;

    @PreAuthorize("hasRole('ADVOCATE')")
    @PostMapping("/cases/{caseId}/bills")
    public ResponseEntity<CaseBillResponse> create(@PathVariable String caseId, Principal principal,
            @RequestHeader("Idempotency-Key") String key, @RequestBody @Valid CreateCaseBillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(billingService.createBill(caseId, principal.getName(), key, request));
    }

    @GetMapping("/cases/{caseId}/bills")
    public List<CaseBillResponse> list(@PathVariable String caseId, Principal principal) { return billingService.listCaseBills(caseId, principal.getName()); }

    @PreAuthorize("hasRole('CLIENT')")
    @GetMapping("/bills/{billId}/payments/mpesa/quote")
    public MpesaPaymentQuoteResponse quote(@PathVariable String billId, Principal principal) { return paymentService.quote(billId, principal.getName()); }

    @PreAuthorize("hasRole('CLIENT')")
    @PostMapping("/bills/{billId}/payments/mpesa")
    public ResponseEntity<PaymentAttemptResponse> pay(@PathVariable String billId, Principal principal,
            @RequestHeader("Idempotency-Key") String key, @RequestBody @Valid InitiateMpesaPaymentRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(paymentService.initiate(billId, principal.getName(), key, request.phoneNumber()));
    }

    @GetMapping("/bills/{billId}/payments/{attemptId}")
    public PaymentAttemptResponse status(@PathVariable String billId, @PathVariable String attemptId, Principal principal) {
        return paymentService.getStatus(billId, attemptId, principal.getName());
    }

    @GetMapping("/bills/{billId}/payments/latest")
    public PaymentAttemptResponse latest(@PathVariable String billId, Principal principal) {
        return paymentService.latest(billId, principal.getName());
    }
}
