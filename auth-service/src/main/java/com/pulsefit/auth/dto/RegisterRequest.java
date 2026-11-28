package com.pulsefit.auth.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RegisterRequest(
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 20, message = "Username must be 3 to 20 characters")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "Username may contain only letters, numbers, and underscores")
    String username,

    @NotBlank(message = "Full name is required")
    @Size(max = 120, message = "Full name is too long")
    String fullName,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
    String phone,

    @Email(message = "Invalid email format")
    @Size(max = 160, message = "Email is too long")
    String email,

    @NotNull(message = "Date of birth is required")
    @PastOrPresent(message = "Date of birth cannot be in the future")
    LocalDate dateOfBirth,

    @Pattern(regexp = "^(MALE|FEMALE|OTHER|PREFER_NOT_TO_SAY)?$", message = "Gender is not recognized")
    String gender,

    @NotNull(message = "Height is required")
    @DecimalMin(value = "50", message = "Height must be at least 50 cm")
    @DecimalMax(value = "250", message = "Height must be at most 250 cm")
    BigDecimal heightCm,

    @NotNull(message = "Weight is required")
    @DecimalMin(value = "2", message = "Weight must be at least 2 kg")
    @DecimalMax(value = "300", message = "Weight must be at most 300 kg")
    BigDecimal weightKg,

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters long")
    String password
) {}
