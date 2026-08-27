package com.lawconnect.server.dto;

import com.lawconnect.server.model.PaymentAttemptStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PaymentAttemptResponse(String id, String billId, PaymentAttemptStatus status,
        BigDecimal billPrincipalAmount, BigDecimal clientCollectionChargeAmount,
        BigDecimal estimatedClientTotalDebitAmount, String tariffVersion, String phoneNumberMasked,
        String receiptNumberMasked, String resultDescription, OffsetDateTime initiatedAt,
        OffsetDateTime completedAt) {}
