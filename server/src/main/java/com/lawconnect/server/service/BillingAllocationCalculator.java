package com.lawconnect.server.service;

import org.springframework.stereotype.Service;
import java.math.*;

@Service
public class BillingAllocationCalculator {
    public Allocation calculate(BigDecimal gross, int feeBps) {
        BigDecimal normalized = gross.setScale(2);
        BigDecimal fee = normalized.multiply(BigDecimal.valueOf(feeBps)).divide(BigDecimal.valueOf(10000), 2, RoundingMode.HALF_UP);
        return new Allocation(normalized, fee, normalized.subtract(fee));
    }
    public record Allocation(BigDecimal gross, BigDecimal platformFee, BigDecimal advocateNet) {}
}
