package com.lawconnect.server.service;

import com.lawconnect.server.exception.DomainException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MpesaPhoneServiceTests {
    private final MpesaPhoneService service = new MpesaPhoneService();
    @Test void normalizesSupportedKenyanFormats() {
        assertEquals("254712345678", service.normalize("0712345678"));
        assertEquals("254112345678", service.normalize("0112345678"));
        assertEquals("254712345678", service.normalize("+254 712 345 678"));
        assertEquals("254712345678", service.normalize("254712345678"));
    }
    @Test void rejectsInvalidNumbers() { assertThrows(DomainException.class, () -> service.normalize("0723")); }
}
