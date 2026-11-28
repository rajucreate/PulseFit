package com.pulsefit.auth.controller;

import com.pulsefit.auth.dto.*;
import com.pulsefit.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public AuthResponse register(
      @Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
    return authService.register(request, getClientIp(httpRequest));
  }

  @PostMapping("/login")
  public AuthResponse login(
      @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
    return authService.login(request, getClientIp(httpRequest));
  }

  @PostMapping("/password-change")
  public InvitationDtos.MessageResponse changePassword(
      @Valid @RequestBody PasswordChangeRequest request, Authentication authentication) {
    Long userId = (Long) authentication.getPrincipal();
    return authService.changePassword(userId, request);
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(Authentication authentication, HttpServletRequest httpRequest) {
    if (authentication != null && authentication.getPrincipal() instanceof Long userId) {
      authService.logout(userId, authentication.getName(), getClientIp(httpRequest));
    }
  }

  @GetMapping("/me")
  public UserSummary me(Authentication authentication) {
    if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
      throw new IllegalArgumentException("User not authenticated");
    }
    return authService.getCurrentUser(userId);
  }

  @PostMapping("/refresh")
  public AuthResponse refresh(Authentication authentication, HttpServletRequest httpRequest) {
    if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
      throw new IllegalArgumentException("User not authenticated");
    }
    return authService.refresh(userId, authentication.getName(), getClientIp(httpRequest));
  }

  private String getClientIp(HttpServletRequest request) {
    String xf = request.getHeader("X-Forwarded-For");
    if (xf != null && !xf.isBlank()) {
      return xf.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }
}

