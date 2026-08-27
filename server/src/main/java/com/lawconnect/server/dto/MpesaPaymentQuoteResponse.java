package com.lawconnect.server.dto;

import java.math.BigDecimal;

public record MpesaPaymentQuoteResponse(BigDecimal billPrincipalAmount,
        BigDecimal clientCollectionChargeAmount, BigDecimal estimatedClientTotalDebitAmount,
        String tariffVersion, String profilePhone) {}
