package com.lawconnect.server.dto;

import java.math.BigDecimal;

public record AdvocateBalanceResponse(String currency, BigDecimal availableBalance,
        BigDecimal processingPayoutAmount, BigDecimal totalEarned, String profilePhone) {}
