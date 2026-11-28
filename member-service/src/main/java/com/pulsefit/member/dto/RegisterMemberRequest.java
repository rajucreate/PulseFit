package com.pulsefit.member.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RegisterMemberRequest(
    @NotBlank String name,
    String email,
    @NotBlank @Pattern(regexp = "^[0-9]{10}$") String contact,
    @NotNull @PastOrPresent LocalDate dateOfBirth,
    String gender,
    @NotNull @DecimalMin("50") @DecimalMax("250") BigDecimal heightCm,
    @NotNull @DecimalMin("2") @DecimalMax("300") BigDecimal weightKg
) {}
