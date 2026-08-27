package com.lawconnect.server.dto;

import com.lawconnect.server.model.LedgerEntryType;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record LedgerEntryResponse(String id, LedgerEntryType entryType, BigDecimal amount,
        String description, OffsetDateTime createdAt) {}
