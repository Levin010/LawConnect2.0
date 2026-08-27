package com.lawconnect.server.dto;

import jakarta.validation.constraints.NotBlank;

public record InitiateMpesaPaymentRequest(@NotBlank String phoneNumber) {}
