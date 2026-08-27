package com.lawconnect.server.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "mpesa_payment_attempts")
public class MpesaPaymentAttempt {
    @Id private String id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "bill_id", nullable = false) private CaseBill bill;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "client_id", nullable = false) private User client;
    @Column(nullable = false, length = 32) private String provider = "MPESA";
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private PaymentAttemptStatus status = PaymentAttemptStatus.CREATED;
    @Column(name = "bill_principal_amount", nullable = false, precision = 19, scale = 2) private BigDecimal billPrincipalAmount;
    @Column(name = "client_collection_charge_amount", nullable = false, precision = 19, scale = 2) private BigDecimal clientCollectionChargeAmount;
    @Column(name = "estimated_client_total_debit_amount", nullable = false, precision = 19, scale = 2) private BigDecimal estimatedClientTotalDebitAmount;
    @Column(name = "requested_amount", nullable = false, precision = 19, scale = 2) private BigDecimal requestedAmount;
    @Column(name = "tariff_version", nullable = false, length = 64) private String tariffVersion;
    @Column(name = "phone_number", nullable = false, length = 32) private String phoneNumber;
    @Column(name = "idempotency_key", nullable = false, length = 64) private String idempotencyKey;
    @Column(name = "merchant_request_id", unique = true) private String merchantRequestId;
    @Column(name = "checkout_request_id", unique = true) private String checkoutRequestId;
    @Column(name = "mpesa_receipt_number", unique = true) private String mpesaReceiptNumber;
    @Column(name = "provider_result_code", length = 64) private String providerResultCode;
    @Column(name = "provider_result_description", length = 512) private String providerResultDescription;
    @Column(name = "initiated_at", nullable = false) private OffsetDateTime initiatedAt;
    @Column(name = "completed_at") private OffsetDateTime completedAt;
    @Column(name = "last_reconciled_at") private OffsetDateTime lastReconciledAt;
    @Column(name = "reconciliation_attempts", nullable = false) private int reconciliationAttempts;
    @PrePersist void prePersist() { if (id == null) id = UUID.randomUUID().toString(); if (initiatedAt == null) initiatedAt = OffsetDateTime.now(); }
}
