package com.lawconnect.server.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.lawconnect.server.dto.*;
import com.lawconnect.server.exception.DomainException;
import com.lawconnect.server.model.*;
import com.lawconnect.server.repository.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdvocateWalletService {
    private static final Logger log = LoggerFactory.getLogger(AdvocateWalletService.class);
    private final UserRepository userRepository; private final AdvocateLedgerEntryRepository ledgerRepository;
    private final AdvocatePayoutRepository payoutRepository; private final MpesaTariffService tariffService;
    private final MpesaPhoneService phoneService; private final MpesaClient mpesaClient;
    private final BillingRateLimiter rateLimiter; private final BillingService billingService;
    private final com.lawconnect.server.config.BillingProperties properties;

    @Transactional(readOnly = true)
    public AdvocateBalanceResponse balance(String username) {
        User advocate = userRepository.findByUsername(username).orElseThrow();
        return new AdvocateBalanceResponse("KES", money(ledgerRepository.availableBalance(advocate.getId())), money(payoutRepository.processingAmount(advocate.getId())), money(ledgerRepository.totalEarned(advocate.getId())), advocate.getPhone());
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> ledger(String username) {
        User advocate = userRepository.findByUsername(username).orElseThrow();
        return ledgerRepository.findTop100ByAdvocateIdOrderByCreatedAtDesc(advocate.getId()).stream()
                .map(e -> new LedgerEntryResponse(e.getId(), e.getEntryType(), e.getAmount(), e.getDescription(), e.getCreatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public List<AdvocatePayoutResponse> payouts(String username) {
        User advocate = userRepository.findByUsername(username).orElseThrow();
        return payoutRepository.findByAdvocateIdOrderByRequestedAtDesc(advocate.getId()).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PayoutQuoteResponse quote(String username, BigDecimal amount) {
        userRepository.findByUsername(username).orElseThrow();
        if (amount == null || amount.compareTo(properties.getMinimumWithdrawalAmount()) < 0 || amount.stripTrailingZeros().scale() > 0)
            throw new DomainException("INVALID_PAYOUT_AMOUNT", "Withdrawal must be a whole KES amount of at least KES 100", HttpStatus.BAD_REQUEST);
        BigDecimal charge;
        try { charge = tariffService.payoutCharge(amount); }
        catch (IllegalArgumentException ex) { throw new DomainException("MPESA_AMOUNT_UNSUPPORTED", "Payout amount exceeds the supported M-Pesa range", HttpStatus.BAD_REQUEST); }
        return new PayoutQuoteResponse(amount.setScale(2), charge, amount.add(charge).setScale(2), tariffService.version());
    }

    @Transactional(noRollbackFor = DomainException.class)
    public AdvocatePayoutResponse requestPayout(String username, String key, CreatePayoutRequest request) {
        billingService.requireIdempotencyKey(key); rateLimiter.check("payout:" + username, 3);
        User advocate = userRepository.findByUsernameForUpdate(username).orElseThrow();
        Optional<AdvocatePayout> replay = payoutRepository.findByAdvocateIdAndIdempotencyKey(advocate.getId(), key);
        if (replay.isPresent()) return toResponse(replay.get());
        BigDecimal amount = request.amount().setScale(2);
        if (amount.compareTo(properties.getMinimumWithdrawalAmount()) < 0 || amount.stripTrailingZeros().scale() > 0)
            throw new DomainException("INVALID_PAYOUT_AMOUNT", "Withdrawal must be a whole KES amount of at least KES 100", HttpStatus.BAD_REQUEST);
        String phone = phoneService.normalize(request.phoneNumber()); BigDecimal charge;
        try { charge = tariffService.payoutCharge(amount); }
        catch (IllegalArgumentException ex) { throw new DomainException("MPESA_AMOUNT_UNSUPPORTED", "Payout amount exceeds the supported M-Pesa range", HttpStatus.BAD_REQUEST); }
        BigDecimal debit = amount.add(charge);
        BigDecimal available = money(ledgerRepository.availableBalance(advocate.getId()));
        if (debit.compareTo(available) > 0) throw new DomainException("INSUFFICIENT_ADVOCATE_BALANCE", "Available balance must cover the payout and M-Pesa B2C charge", HttpStatus.CONFLICT);
        AdvocatePayout payout = new AdvocatePayout(); payout.setAdvocate(advocate); payout.setAmount(amount); payout.setAdvocateB2cChargeAmount(charge);
        payout.setWalletDebitAmount(debit); payout.setTariffVersion(tariffService.version()); payout.setPhoneNumber(phone); payout.setIdempotencyKey(key); payoutRepository.saveAndFlush(payout);
        AdvocateLedgerEntry reserve = new AdvocateLedgerEntry(); reserve.setAdvocate(advocate); reserve.setEntryType(LedgerEntryType.PAYOUT_DEBIT); reserve.setAmount(debit.negate()); reserve.setPayout(payout);
        reserve.setDescription("Reserved for M-Pesa payout " + payout.getId()); ledgerRepository.saveAndFlush(reserve);
        try {
            JsonNode response = mpesaClient.initiateB2c(phone, amount, payout.getId());
            payout.setConversationId(text(response, "ConversationID")); payout.setOriginatorConversationId(text(response, "OriginatorConversationID"));
            payout.setProviderResultCode(text(response, "ResponseCode")); payout.setProviderResultDescription(safe(text(response, "ResponseDescription")));
            if (!"0".equals(payout.getProviderResultCode())) { payout.setStatus(PayoutStatus.FAILED); payout.setCompletedAt(OffsetDateTime.now()); release(payout); }
            else payout.setStatus(PayoutStatus.SUBMITTED);
            payoutRepository.save(payout); log.info("MPESA_B2C_SUBMITTED payoutId={} advocateId={} phone={}", payout.getId(), advocate.getId(), phoneService.mask(phone));
            return toResponse(payout);
        } catch (DomainException ex) {
            payout.setStatus(PayoutStatus.FAILED); payout.setCompletedAt(OffsetDateTime.now()); payout.setProviderResultCode("PROVIDER_UNAVAILABLE"); payout.setProviderResultDescription("M-Pesa sandbox was unavailable"); payoutRepository.save(payout); release(payout); throw ex;
        }
    }

    @Transactional
    public void processB2cResult(JsonNode body) {
        JsonNode result = body.path("Result"); String conversation = text(result, "ConversationID"); String originator = text(result, "OriginatorConversationID");
        Optional<AdvocatePayout> found = payoutRepository.findByConversationIdOrOriginatorConversationId(conversation, originator);
        if (found.isEmpty()) { log.info("MPESA_B2C_RESULT_UNKNOWN conversationSuffix={}", suffix(conversation)); return; }
        AdvocatePayout payout = payoutRepository.findByIdForUpdate(found.get().getId()).orElseThrow();
        if (payout.getStatus() == PayoutStatus.SUCCESSFUL || payout.getStatus() == PayoutStatus.FAILED) return;
        String code = result.path("ResultCode").asText(); payout.setProviderResultCode(code); payout.setProviderResultDescription(safe(result.path("ResultDesc").asText()));
        if ("0".equals(code)) { payout.setStatus(PayoutStatus.SUCCESSFUL); payout.setTransactionId(resultParameter(result.path("ResultParameters").path("ResultParameter"), "TransactionID")); payout.setCompletedAt(OffsetDateTime.now()); }
        else { payout.setStatus(PayoutStatus.FAILED); payout.setCompletedAt(OffsetDateTime.now()); release(payout); }
        payoutRepository.save(payout); log.info("MPESA_B2C_COMPLETED payoutId={} status={}", payout.getId(), payout.getStatus());
    }

    @Transactional
    public void processB2cTimeout(JsonNode body) {
        JsonNode result = body.path("Result"); String conversation = text(result, "ConversationID"); String originator = text(result, "OriginatorConversationID");
        payoutRepository.findByConversationIdOrOriginatorConversationId(conversation, originator).ifPresent(found -> {
            AdvocatePayout payout = payoutRepository.findByIdForUpdate(found.getId()).orElseThrow();
            if (payout.getStatus() == PayoutStatus.SUBMITTED || payout.getStatus() == PayoutStatus.REQUESTED) {
                payout.setStatus(PayoutStatus.TIMED_OUT); payout.setProviderResultCode("TIMEOUT"); payout.setProviderResultDescription("Provider result timed out; balance remains reserved pending reconciliation"); payoutRepository.save(payout);
            }
        });
    }

    private void release(AdvocatePayout payout) {
        if (ledgerRepository.existsByPayoutIdAndEntryType(payout.getId(), LedgerEntryType.PAYOUT_RELEASE)) return;
        AdvocateLedgerEntry release = new AdvocateLedgerEntry(); release.setAdvocate(payout.getAdvocate()); release.setEntryType(LedgerEntryType.PAYOUT_RELEASE); release.setAmount(payout.getWalletDebitAmount()); release.setPayout(payout);
        release.setDescription("Released failed M-Pesa payout " + payout.getId()); ledgerRepository.save(release);
    }
    private AdvocatePayoutResponse toResponse(AdvocatePayout p) { return new AdvocatePayoutResponse(p.getId(), p.getAmount(), p.getAdvocateB2cChargeAmount(), p.getWalletDebitAmount(), p.getTariffVersion(), phoneService.mask(p.getPhoneNumber()), p.getStatus(), p.getTransactionId() == null ? null : "***" + suffix(p.getTransactionId()), p.getProviderResultDescription(), p.getRequestedAt(), p.getCompletedAt()); }
    private BigDecimal money(BigDecimal value) { return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2); }
    private String text(JsonNode node, String name) { String value = node.path(name).asText(null); return value == null || value.isBlank() ? null : value; }
    private String safe(String value) { if (value == null) return null; String clean = value.replaceAll("[\\r\\n]", " "); return clean.substring(0, Math.min(512, clean.length())); }
    private String suffix(String value) { return value == null ? "" : value.substring(Math.max(0, value.length() - 6)); }
    private String resultParameter(JsonNode items, String key) { if (items.isArray()) for (JsonNode item : items) if (key.equals(item.path("Key").asText())) return item.path("Value").asText(null); return null; }
}
