package com.lawconnect.server.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreatePayoutRequest(
        @NotNull @DecimalMin("100") @Digits(integer = 17, fraction = 0) BigDecimal amount,
        @NotBlank String phoneNumber) {}
