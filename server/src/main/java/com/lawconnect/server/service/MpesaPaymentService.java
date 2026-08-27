package com.lawconnect.server.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.lawconnect.server.config.BillingProperties;
import com.lawconnect.server.dto.PaymentAttemptResponse;
import com.lawconnect.server.dto.MpesaPaymentQuoteResponse;
import com.lawconnect.server.exception.DomainException;
import com.lawconnect.server.model.*;
import com.lawconnect.server.repository.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.OffsetDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MpesaPaymentService {
    private static final Logger log = LoggerFactory.getLogger(MpesaPaymentService.class);
    private static final Set<PaymentAttemptStatus> ACTIVE = Set.of(PaymentAttemptStatus.CREATED, PaymentAttemptStatus.SUBMITTED, PaymentAttemptStatus.TIMED_OUT);
    private final CaseBillRepository billRepository;
    private final MpesaPaymentAttemptRepository attemptRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final AdvocateLedgerEntryRepository ledgerRepository;
    private final UserRepository userRepository;
    private final BillingProperties properties;
    private final BillingService billingService;
    private final MpesaPhoneService phoneService;
    private final MpesaTariffService tariffService;
    private final MpesaClient mpesaClient;
    private final BillingRateLimiter rateLimiter;
    private final BillingAllocationCalculator allocationCalculator;

    @Transactional(noRollbackFor = DomainException.class)
    public PaymentAttemptResponse initiate(String billId, String username, String idempotencyKey, String rawPhone) {
        billingService.requireIdempotencyKey(idempotencyKey);
        rateLimiter.check("payment:" + username, 5);
        User client = userRepository.findByUsername(username).orElseThrow();
        Optional<MpesaPaymentAttempt> replay = attemptRepository.findByClientIdAndIdempotencyKey(client.getId(), idempotencyKey);
        if (replay.isPresent()) return toResponse(replay.get());
        CaseBill bill = billRepository.findByIdForUpdate(billId).orElseThrow(() -> new DomainException("BILL_NOT_FOUND", "Bill not found", HttpStatus.NOT_FOUND));
        if (!bill.getClient().getId().equals(client.getId())) throw new DomainException("BILL_ACCESS_DENIED", "Only the assigned client can pay this bill", HttpStatus.FORBIDDEN);
        if (bill.getStatus() == BillStatus.PAID) throw new DomainException("BILL_ALREADY_PAID", "This bill is already paid", HttpStatus.CONFLICT);
        Optional<MpesaPaymentAttempt> active = attemptRepository.findFirstByBillIdAndStatusInOrderByInitiatedAtDesc(billId, ACTIVE);
        if (active.isPresent()) return toResponse(active.get());

        String phone = phoneService.normalize(rawPhone);
        BigDecimal charge;
        try { charge = tariffService.clientCharge(bill.getAmount()); }
        catch (IllegalArgumentException ex) { throw new DomainException("MPESA_AMOUNT_UNSUPPORTED", "Bill amount exceeds the supported M-Pesa range", HttpStatus.BAD_REQUEST); }
        MpesaPaymentAttempt attempt = new MpesaPaymentAttempt(); attempt.setBill(bill); attempt.setClient(client);
        attempt.setBillPrincipalAmount(bill.getAmount()); attempt.setRequestedAmount(bill.getAmount());
        attempt.setClientCollectionChargeAmount(charge); attempt.setEstimatedClientTotalDebitAmount(bill.getAmount().add(charge));
        attempt.setTariffVersion(tariffService.version()); attempt.setPhoneNumber(phone); attempt.setIdempotencyKey(idempotencyKey);
        attemptRepository.saveAndFlush(attempt);
        try {
            JsonNode response = mpesaClient.initiateStk(phone, bill.getAmount(), bill.getId());
            String responseCode = text(response, "ResponseCode");
            attempt.setMerchantRequestId(text(response, "MerchantRequestID")); attempt.setCheckoutRequestId(text(response, "CheckoutRequestID"));
            attempt.setProviderResultCode(responseCode); attempt.setProviderResultDescription(safe(text(response, "ResponseDescription")));
            if (!"0".equals(responseCode) || attempt.getCheckoutRequestId() == null) {
                attempt.setStatus(PaymentAttemptStatus.FAILED); attempt.setCompletedAt(OffsetDateTime.now());
            } else attempt.setStatus(PaymentAttemptStatus.SUBMITTED);
            attemptRepository.save(attempt);
            log.info("MPESA_STK_SUBMITTED attemptId={} billId={} phone={}", attempt.getId(), billId, phoneService.mask(phone));
            return toResponse(attempt);
        } catch (DomainException ex) {
            attempt.setStatus(PaymentAttemptStatus.FAILED); attempt.setCompletedAt(OffsetDateTime.now()); attempt.setProviderResultCode("PROVIDER_UNAVAILABLE");
            attempt.setProviderResultDescription("M-Pesa sandbox was unavailable"); attemptRepository.save(attempt);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public MpesaPaymentQuoteResponse quote(String billId, String username) {
        CaseBill bill = billRepository.findById(billId).orElseThrow(() -> new DomainException("BILL_NOT_FOUND", "Bill not found", HttpStatus.NOT_FOUND));
        User client = userRepository.findByUsername(username).orElseThrow();
        if (!bill.getClient().getId().equals(client.getId())) throw new DomainException("BILL_ACCESS_DENIED", "Only the assigned client can pay this bill", HttpStatus.FORBIDDEN);
        BigDecimal charge;
        try { charge = tariffService.clientCharge(bill.getAmount()); }
        catch (IllegalArgumentException ex) { throw new DomainException("MPESA_AMOUNT_UNSUPPORTED", "Bill amount exceeds the supported M-Pesa range", HttpStatus.BAD_REQUEST); }
        return new MpesaPaymentQuoteResponse(bill.getAmount(), charge, bill.getAmount().add(charge), tariffService.version(), client.getPhone());
    }

    @Transactional(readOnly = true)
    public PaymentAttemptResponse latest(String billId, String username) {
        MpesaPaymentAttempt attempt = attemptRepository.findFirstByBillIdOrderByInitiatedAtDesc(billId)
                .orElseThrow(() -> new DomainException("PAYMENT_NOT_FOUND", "No payment attempt exists for this bill", HttpStatus.NOT_FOUND));
        billingService.assertParticipant(attempt.getBill().getLegalCase(), username);
        return toResponse(attempt);
    }

    @Transactional(readOnly = true)
    public PaymentAttemptResponse getStatus(String billId, String attemptId, String username) {
        MpesaPaymentAttempt attempt = attemptRepository.findById(attemptId).orElseThrow(() -> new DomainException("PAYMENT_NOT_FOUND", "Payment attempt not found", HttpStatus.NOT_FOUND));
        if (!attempt.getBill().getId().equals(billId)) throw new DomainException("PAYMENT_NOT_FOUND", "Payment attempt not found", HttpStatus.NOT_FOUND);
        billingService.assertParticipant(attempt.getBill().getLegalCase(), username);
        return toResponse(attempt);
    }

    @Transactional
    public void processStkCallback(JsonNode body) {
        JsonNode callback = body.path("Body").path("stkCallback");
        String checkout = nullable(callback.path("CheckoutRequestID").asText(null));
        if (checkout == null) { log.warn("MPESA_STK_CALLBACK_MALFORMED"); return; }
        Optional<MpesaPaymentAttempt> found = attemptRepository.findByCheckoutRequestId(checkout);
        if (found.isEmpty()) { log.info("MPESA_STK_CALLBACK_UNKNOWN_LOCAL_ATTEMPT checkoutSuffix={}", suffix(checkout)); return; }
        MpesaPaymentAttempt attempt = attemptRepository.findByIdForUpdate(found.get().getId()).orElseThrow();
        String code = callback.path("ResultCode").asText(); String description = safe(callback.path("ResultDesc").asText());
        if (!"0".equals(code)) { markFailure(attempt, code, description); return; }
        JsonNode metadata = callback.path("CallbackMetadata").path("Item");
        completeSuccess(attempt, decimalMetadata(metadata, "Amount"), stringMetadata(metadata, "MpesaReceiptNumber"), stringMetadata(metadata, "PhoneNumber"), code, description);
    }

    @Transactional
    public void reconcile(MpesaPaymentAttempt candidate) {
        MpesaPaymentAttempt attempt = attemptRepository.findByIdForUpdate(candidate.getId()).orElseThrow();
        if (!ACTIVE.contains(attempt.getStatus()) || attempt.getCheckoutRequestId() == null) return;
        JsonNode response = mpesaClient.queryStk(attempt.getCheckoutRequestId());
        attempt.setLastReconciledAt(OffsetDateTime.now()); attempt.setReconciliationAttempts(attempt.getReconciliationAttempts() + 1);
        String code = text(response, "ResultCode"); String description = safe(text(response, "ResultDesc"));
        if ("0".equals(code)) {
            BigDecimal amount = response.has("Amount") ? response.path("Amount").decimalValue() : null;
            String receipt = nullable(response.path("MpesaReceiptNumber").asText(null));
            String phone = nullable(response.path("PhoneNumber").asText(null));
            if (amount != null && receipt != null) completeSuccess(attempt, amount, receipt, phone, code, description);
            else { attempt.setProviderResultCode(code); attempt.setProviderResultDescription("Successful query awaiting verifiable receipt metadata"); attemptRepository.save(attempt); }
        } else if (isFinalFailure(code)) markFailure(attempt, code, description);
        else {
            attempt.setProviderResultCode(code); attempt.setProviderResultDescription(description);
            if (attempt.getReconciliationAttempts() >= 10) attempt.setStatus(PaymentAttemptStatus.TIMED_OUT);
            attemptRepository.save(attempt);
        }
    }

    private void completeSuccess(MpesaPaymentAttempt attempt, BigDecimal amount, String receipt, String callbackPhone, String code, String description) {
        if (attempt.getStatus() == PaymentAttemptStatus.SUCCESSFUL) return;
        if (attempt.getStatus() == PaymentAttemptStatus.FAILED || attempt.getStatus() == PaymentAttemptStatus.CANCELLED) { log.warn("MPESA_STK_CALLBACK_CONFLICT attemptId={}", attempt.getId()); return; }
        if (amount == null || amount.setScale(2).compareTo(attempt.getRequestedAmount()) != 0 || receipt == null || receipt.isBlank()) {
            attempt.setProviderResultCode("VALIDATION_FAILED"); attempt.setProviderResultDescription("Provider success metadata did not match the payment request"); attemptRepository.save(attempt); return;
        }
        if (callbackPhone != null) {
            try { if (!phoneService.normalize(callbackPhone).equals(attempt.getPhoneNumber())) { attempt.setProviderResultCode("PHONE_MISMATCH"); attemptRepository.save(attempt); return; } }
            catch (DomainException ex) { attempt.setProviderResultCode("PHONE_MISMATCH"); attemptRepository.save(attempt); return; }
        }
        CaseBill bill = billRepository.findByIdForUpdate(attempt.getBill().getId()).orElseThrow();
        if (bill.getStatus() == BillStatus.PAID || allocationRepository.existsByBillId(bill.getId())) return;
        attempt.setStatus(PaymentAttemptStatus.SUCCESSFUL); attempt.setMpesaReceiptNumber(receipt); attempt.setProviderResultCode(code);
        attempt.setProviderResultDescription(description); attempt.setCompletedAt(OffsetDateTime.now()); attemptRepository.save(attempt);
        bill.setStatus(BillStatus.PAID); bill.setPaidAt(OffsetDateTime.now()); billRepository.save(bill);
        BillingAllocationCalculator.Allocation split = allocationCalculator.calculate(attempt.getRequestedAmount(), properties.getPlatformFeeBps());
        PaymentAllocation allocation = new PaymentAllocation(); allocation.setPaymentAttempt(attempt); allocation.setBill(bill); allocation.setAdvocate(bill.getAdvocate());
        allocation.setGrossAmount(split.gross()); allocation.setPlatformFeeBps(properties.getPlatformFeeBps()); allocation.setPlatformFeeAmount(split.platformFee()); allocation.setAdvocateNetAmount(split.advocateNet()); allocationRepository.save(allocation);
        AdvocateLedgerEntry entry = new AdvocateLedgerEntry(); entry.setAdvocate(bill.getAdvocate()); entry.setEntryType(LedgerEntryType.EARNING_CREDIT);
        entry.setAmount(allocation.getAdvocateNetAmount()); entry.setPaymentAllocation(allocation); entry.setDescription("Earning from case bill " + bill.getId()); ledgerRepository.save(entry);
        log.info("MPESA_PAYMENT_COMPLETED attemptId={} billId={} receiptSuffix={}", attempt.getId(), bill.getId(), suffix(receipt));
    }

    private void markFailure(MpesaPaymentAttempt attempt, String code, String description) {
        if (attempt.getStatus() == PaymentAttemptStatus.SUCCESSFUL) return;
        attempt.setStatus("1032".equals(code) ? PaymentAttemptStatus.CANCELLED : PaymentAttemptStatus.FAILED);
        attempt.setProviderResultCode(code); attempt.setProviderResultDescription(description); attempt.setCompletedAt(OffsetDateTime.now()); attemptRepository.save(attempt);
    }

    private PaymentAttemptResponse toResponse(MpesaPaymentAttempt a) { return new PaymentAttemptResponse(a.getId(), a.getBill().getId(), a.getStatus(), a.getBillPrincipalAmount(), a.getClientCollectionChargeAmount(), a.getEstimatedClientTotalDebitAmount(), a.getTariffVersion(), phoneService.mask(a.getPhoneNumber()), maskReceipt(a.getMpesaReceiptNumber()), a.getProviderResultDescription(), a.getInitiatedAt(), a.getCompletedAt()); }
    private String text(JsonNode node, String field) { return nullable(node.path(field).asText(null)); }
    private String nullable(String value) { return value == null || value.isBlank() ? null : value; }
    private String safe(String value) { if (value == null) return null; String clean = value.replaceAll("[\\r\\n]", " "); return clean.substring(0, Math.min(512, clean.length())); }
    private String suffix(String value) { return value == null ? "" : value.substring(Math.max(0, value.length() - 6)); }
    private String maskReceipt(String value) { return value == null ? null : "***" + suffix(value); }
    private boolean isFinalFailure(String code) { return code != null && Set.of("1","1032","1037","2001").contains(code); }
    private String stringMetadata(JsonNode items, String name) { if (items.isArray()) for (JsonNode item : items) if (name.equals(item.path("Name").asText())) return nullable(item.path("Value").asText(null)); return null; }
    private BigDecimal decimalMetadata(JsonNode items, String name) { String value = stringMetadata(items, name); try { return value == null ? null : new BigDecimal(value); } catch (NumberFormatException ex) { return null; } }
}
