package com.lawconnect.server.dto;

import com.lawconnect.server.model.BillStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record CaseBillResponse(String id, String caseId, BigDecimal amount, String currency,
        String description, BillStatus status, OffsetDateTime createdAt, OffsetDateTime paidAt,
        String receiptNumberMasked) {}
