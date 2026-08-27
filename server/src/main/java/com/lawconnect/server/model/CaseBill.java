package com.lawconnect.server.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "case_bills")
public class CaseBill {
    @Id private String id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "case_id", nullable = false) private LegalCase legalCase;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "client_id", nullable = false) private User client;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "advocate_id", nullable = false) private User advocate;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Column(nullable = false, length = 3) private String currency = "KES";
    @Column(nullable = false, columnDefinition = "TEXT") private String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private BillStatus status = BillStatus.PENDING;
    @Column(name = "idempotency_key", nullable = false, length = 64) private String idempotencyKey;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(name = "paid_at") private OffsetDateTime paidAt;
    @PrePersist void prePersist() { if (id == null) id = UUID.randomUUID().toString(); if (createdAt == null) createdAt = OffsetDateTime.now(); }
}
