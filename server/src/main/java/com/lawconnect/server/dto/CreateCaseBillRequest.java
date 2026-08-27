package com.lawconnect.server.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateCaseBillRequest(
        @NotNull @DecimalMin("1000") @Digits(integer = 17, fraction = 0) BigDecimal amount,
        @NotBlank @Size(max = 1000) String description) {}
