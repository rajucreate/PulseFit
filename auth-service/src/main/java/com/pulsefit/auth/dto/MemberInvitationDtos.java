package com.pulsefit.auth.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class MemberInvitationDtos {
  private MemberInvitationDtos() {}

  public record CreateRequest(
      @NotBlank(message = "Username is required")
      @Size(min = 4, max = 20, message = "Username must be 4 to 20 characters")
      @Pattern(
          regexp = "^[A-Za-z0-9_]+$",
          message = "Username must be at least 4 characters with no spaces")
      String username,
      @NotBlank(message = "Full name is required")
      @Size(max = 120, message = "Full name is too long")
      String fullName,
      @NotBlank(message = "Email is required")
      @Email(message = "Invalid email format")
      @Size(max = 160, message = "Email is too long")
      String email,
      @NotBlank(message = "Phone number is required")
      @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
      String phone,
      @NotNull(message = "Height is required")
      @DecimalMin(value = "50", message = "Height must be at least 50 cm")
      @DecimalMax(value = "250", message = "Height must be at most 250 cm")
      BigDecimal heightCm,
      @NotNull(message = "Weight is required")
      @DecimalMin(value = "2", message = "Weight must be at least 2 kg")
      @DecimalMax(value = "300", message = "Weight must be at most 300 kg")
      BigDecimal weightKg) {}

  public record CreatedResponse(
      Long userId,
      String username,
      String email,
      boolean emailSent,
      String message) {}

  public record PendingInvite(
      Long userId,
      String username,
      String fullName,
      String email,
      String phone,
      LocalDateTime initialPasswordExpiresAt) {}
}
