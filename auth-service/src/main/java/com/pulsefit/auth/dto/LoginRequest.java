package com.pulsefit.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @NotBlank(message = "Username, phone, or email is required")
    String email,

    @NotBlank(message = "Password is required")
    String password
) {}

