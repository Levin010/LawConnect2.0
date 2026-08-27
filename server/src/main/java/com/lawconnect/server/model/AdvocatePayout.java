package com.lawconnect.server.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "advocate_payouts")
public class AdvocatePayout {
    @Id private String id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "advocate_id", nullable = false) private User advocate;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Column(name = "advocate_b2c_charge_amount", nullable = false, precision = 19, scale = 2) private BigDecimal advocateB2cChargeAmount;
    @Column(name = "wallet_debit_amount", nullable = false, precision = 19, scale = 2) private BigDecimal walletDebitAmount;
    @Column(name = "tariff_version", nullable = false, length = 64) private String tariffVersion;
    @Column(name = "phone_number", nullable = false, length = 32) private String phoneNumber;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private PayoutStatus status = PayoutStatus.REQUESTED;
    @Column(name = "idempotency_key", nullable = false, length = 64) private String idempotencyKey;
    @Column(name = "conversation_id", unique = true) private String conversationId;
    @Column(name = "originator_conversation_id", unique = true) private String originatorConversationId;
    @Column(name = "transaction_id", unique = true) private String transactionId;
    @Column(name = "provider_result_code", length = 64) private String providerResultCode;
    @Column(name = "provider_result_description", length = 512) private String providerResultDescription;
    @Column(name = "requested_at", nullable = false) private OffsetDateTime requestedAt;
    @Column(name = "completed_at") private OffsetDateTime completedAt;
    @Column(name = "last_reconciled_at") private OffsetDateTime lastReconciledAt;
    @Column(name = "reconciliation_attempts", nullable = false) private int reconciliationAttempts;
    @PrePersist void prePersist() { if (id == null) id = UUID.randomUUID().toString(); if (requestedAt == null) requestedAt = OffsetDateTime.now(); }
}
