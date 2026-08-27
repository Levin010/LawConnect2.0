package com.lawconnect.server.service;

import com.lawconnect.server.config.BillingProperties;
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
import java.util.*;

@Service
@RequiredArgsConstructor
public class BillingService {
    private static final Logger log = LoggerFactory.getLogger(BillingService.class);
    private final LegalCaseRepository legalCaseRepository;
    private final CaseBillRepository billRepository;
    private final MpesaPaymentAttemptRepository attemptRepository;
    private final UserRepository userRepository;
    private final BillingProperties properties;
    private final MpesaPhoneService phoneService;

    @Transactional
    public CaseBillResponse createBill(String caseId, String username, String idempotencyKey, CreateCaseBillRequest request) {
        requireIdempotencyKey(idempotencyKey);
        User advocate = userRepository.findByUsername(username).orElseThrow();
        Optional<CaseBill> existing = billRepository.findByAdvocateIdAndIdempotencyKey(advocate.getId(), idempotencyKey);
        if (existing.isPresent()) return toResponse(existing.get());
        LegalCase legalCase = legalCaseRepository.findByIdForUpdate(caseId)
                .orElseThrow(() -> new DomainException("CASE_NOT_FOUND", "Case not found", HttpStatus.NOT_FOUND));
        if (!legalCase.getAdvocate().getId().equals(advocate.getId())) throw new DomainException("CASE_ACCESS_DENIED", "Only the assigned advocate can bill this case", HttpStatus.FORBIDDEN);
        if (legalCase.getClient() == null) throw new DomainException("CASE_CLIENT_REQUIRED", "Assign a client before creating a bill", HttpStatus.BAD_REQUEST);
        if (legalCase.getStatus() != CaseStatus.OPEN) throw new DomainException("CASE_NOT_BILLABLE", "New bills cannot be created for a closed case", HttpStatus.CONFLICT);
        BigDecimal amount = request.amount().setScale(2);
        if (amount.compareTo(properties.getMinimumBillAmount()) < 0 || amount.stripTrailingZeros().scale() > 0)
            throw new DomainException("INVALID_BILL_AMOUNT", "Bill amount must be a whole KES amount of at least KES 1,000", HttpStatus.BAD_REQUEST);
        CaseBill bill = new CaseBill(); bill.setLegalCase(legalCase); bill.setClient(legalCase.getClient()); bill.setAdvocate(advocate);
        bill.setAmount(amount); bill.setDescription(request.description().trim()); bill.setIdempotencyKey(idempotencyKey);
        billRepository.save(bill);
        log.info("BILL_CREATED billId={} caseId={} advocateId={}", bill.getId(), caseId, advocate.getId());
        return toResponse(bill);
    }

    @Transactional(readOnly = true)
    public List<CaseBillResponse> listCaseBills(String caseId, String username) {
        LegalCase legalCase = legalCaseRepository.findById(caseId).orElseThrow(() -> new DomainException("CASE_NOT_FOUND", "Case not found", HttpStatus.NOT_FOUND));
        assertParticipant(legalCase, username);
        return billRepository.findByLegalCaseIdOrderByCreatedAtDesc(caseId).stream().map(this::toResponse).toList();
    }

    public void assertParticipant(LegalCase legalCase, String username) {
        boolean allowed = legalCase.getAdvocate().getUsername().equals(username) || (legalCase.getClient() != null && legalCase.getClient().getUsername().equals(username));
        User user = userRepository.findByUsername(username).orElseThrow();
        if (!allowed && user.getRole() != Role.ADMIN) throw new DomainException("CASE_ACCESS_DENIED", "You do not have access to this case", HttpStatus.FORBIDDEN);
    }

    public void requireIdempotencyKey(String key) {
        try { UUID.fromString(key); } catch (Exception ex) { throw new DomainException("INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must be a UUID", HttpStatus.BAD_REQUEST); }
    }

    private CaseBillResponse toResponse(CaseBill bill) {
        String receipt = attemptRepository.findFirstByBillIdAndStatusOrderByCompletedAtDesc(bill.getId(), PaymentAttemptStatus.SUCCESSFUL)
                .map(a -> maskReceipt(a.getMpesaReceiptNumber())).orElse(null);
        return new CaseBillResponse(bill.getId(), bill.getLegalCase().getId(), bill.getAmount(), bill.getCurrency(), bill.getDescription(), bill.getStatus(), bill.getCreatedAt(), bill.getPaidAt(), receipt);
    }

    private String maskReceipt(String value) { return value == null || value.length() < 5 ? null : "***" + value.substring(value.length() - 4); }
}
