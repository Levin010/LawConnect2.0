package com.lawconnect.server.dto;

import java.math.BigDecimal;

public record PayoutQuoteResponse(BigDecimal amount, BigDecimal advocateB2cChargeAmount,
        BigDecimal walletDebitAmount, String tariffVersion) {}
