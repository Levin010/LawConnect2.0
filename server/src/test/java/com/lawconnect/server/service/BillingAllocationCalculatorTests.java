package com.lawconnect.server.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class BillingAllocationCalculatorTests {
    private final BillingAllocationCalculator calculator = new BillingAllocationCalculator();
    @Test void splitsGrossTenNinetyAndPreservesTotal() {
        var split = calculator.calculate(new BigDecimal("1001.00"), 1000);
        assertEquals(new BigDecimal("100.10"), split.platformFee());
        assertEquals(new BigDecimal("900.90"), split.advocateNet());
        assertEquals(split.gross(), split.platformFee().add(split.advocateNet()));
    }
}
