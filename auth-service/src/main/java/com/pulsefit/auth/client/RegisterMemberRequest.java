package com.pulsefit.auth.client;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RegisterMemberRequest(
    String name,
    String email,
    String contact,
    LocalDate dateOfBirth,
    String gender,
    BigDecimal heightCm,
    BigDecimal weightKg
) {}
