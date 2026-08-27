package com.lawconnect.server.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "payment_allocations")
public class PaymentAllocation {
    @Id private String id;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "payment_attempt_id", nullable = false, unique = true) private MpesaPaymentAttempt paymentAttempt;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "bill_id", nullable = false, unique = true) private CaseBill bill;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "advocate_id", nullable = false) private User advocate;
    @Column(name = "gross_amount", nullable = false, precision = 19, scale = 2) private BigDecimal grossAmount;
    @Column(name = "platform_fee_bps", nullable = false) private int platformFeeBps;
    @Column(name = "platform_fee_amount", nullable = false, precision = 19, scale = 2) private BigDecimal platformFeeAmount;
    @Column(name = "advocate_net_amount", nullable = false, precision = 19, scale = 2) private BigDecimal advocateNetAmount;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @PrePersist void prePersist() { if (id == null) id = UUID.randomUUID().toString(); if (createdAt == null) createdAt = OffsetDateTime.now(); }
}
