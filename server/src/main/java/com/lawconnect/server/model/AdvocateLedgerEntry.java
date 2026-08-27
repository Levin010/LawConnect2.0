package com.lawconnect.server.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "advocate_ledger_entries")
public class AdvocateLedgerEntry {
    @Id private String id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "advocate_id", nullable = false) private User advocate;
    @Enumerated(EnumType.STRING) @Column(name = "entry_type", nullable = false, length = 32) private LedgerEntryType entryType;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "payment_allocation_id") private PaymentAllocation paymentAllocation;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "payout_id") private AdvocatePayout payout;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
    @Column(nullable = false, length = 255) private String description;
    @PrePersist void prePersist() { if (id == null) id = UUID.randomUUID().toString(); if (createdAt == null) createdAt = OffsetDateTime.now(); }
}
