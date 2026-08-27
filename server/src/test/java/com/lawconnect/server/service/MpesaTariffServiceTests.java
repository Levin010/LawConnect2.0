package com.lawconnect.server.service;

import com.lawconnect.server.config.BillingProperties;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class MpesaTariffServiceTests {
    private MpesaTariffService service() {
        BillingProperties properties = new BillingProperties();
        ReflectionTestUtils.setField(properties, "tariffVersion", "TEST_TARIFF");
        return new MpesaTariffService(properties);
    }
    @Test void usesApprovedPaybillBands() {
        assertEquals(new BigDecimal("10.00"), service().clientCharge(new BigDecimal("1000")));
        assertEquals(new BigDecimal("15.00"), service().clientCharge(new BigDecimal("1001")));
        assertEquals(new BigDecimal("108.00"), service().clientCharge(new BigDecimal("250000")));
    }
    @Test void usesApprovedB2cBands() {
        assertEquals(new BigDecimal("5.00"), service().payoutCharge(new BigDecimal("1000")));
        assertEquals(new BigDecimal("9.00"), service().payoutCharge(new BigDecimal("2500")));
        assertEquals(new BigDecimal("13.00"), service().payoutCharge(new BigDecimal("250000")));
    }
}
