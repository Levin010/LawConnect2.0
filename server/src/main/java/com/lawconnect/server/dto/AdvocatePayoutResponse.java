package com.lawconnect.server.dto;

import com.lawconnect.server.model.PayoutStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record AdvocatePayoutResponse(String id, BigDecimal amount, BigDecimal advocateB2cChargeAmount,
        BigDecimal walletDebitAmount, String tariffVersion, String phoneNumberMasked,
        PayoutStatus status, String transactionIdMasked, String resultDescription,
        OffsetDateTime requestedAt, OffsetDateTime completedAt) {}
