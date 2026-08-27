package com.lawconnect.server.service;

import com.lawconnect.server.exception.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MpesaPhoneService {
    public String normalize(String input) {
        String phone = input == null ? "" : input.replaceAll("[\\s()-]", "");
        if (phone.startsWith("+")) phone = phone.substring(1);
        if (phone.matches("0(7|1)\\d{8}")) phone = "254" + phone.substring(1);
        if (!phone.matches("254(7|1)\\d{8}")) {
            throw new DomainException("INVALID_MPESA_PHONE", "Enter a valid Kenyan M-Pesa number", HttpStatus.BAD_REQUEST);
        }
        return phone;
    }

    public String mask(String value) {
        if (value == null || value.length() < 7) return null;
        return value.substring(0, 5) + "***" + value.substring(value.length() - 3);
    }
}
