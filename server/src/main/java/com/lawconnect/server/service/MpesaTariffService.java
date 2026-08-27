package com.lawconnect.server.service;

import com.lawconnect.server.config.BillingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class MpesaTariffService {
    private final BillingProperties properties;
    private static final int[] UPPER = {49,100,500,1000,1500,2500,3500,5000,7500,10000,15000,20000,25000,30000,35000,40000,45000,50000,70000,250000};
    private static final int[] PAYBILL = {0,0,5,10,15,20,25,34,42,48,57,62,67,72,83,99,103,108,108,108};
    private static final int[] B2C = {0,0,5,5,5,9,9,9,11,11,11,11,13,13,13,13,13,13,13,13};

    public BigDecimal clientCharge(BigDecimal amount) { return charge(amount, PAYBILL); }
    public BigDecimal payoutCharge(BigDecimal amount) { return charge(amount, B2C); }
    public String version() { return properties.getTariffVersion(); }

    private BigDecimal charge(BigDecimal amount, int[] charges) {
        for (int i = 0; i < UPPER.length; i++) if (amount.compareTo(BigDecimal.valueOf(UPPER[i])) <= 0) return BigDecimal.valueOf(charges[i]).setScale(2);
        throw new IllegalArgumentException("M-Pesa amount exceeds the configured KES 250,000 tariff range");
    }
}
