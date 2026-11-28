package com.pulsefit.auth.controller;

import com.pulsefit.auth.dto.MemberInvitationDtos.CreateRequest;
import com.pulsefit.auth.dto.MemberInvitationDtos.CreatedResponse;
import com.pulsefit.auth.dto.MemberInvitationDtos.PendingInvite;
import com.pulsefit.auth.service.MemberInvitationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/member-invitations")
@PreAuthorize("hasRole('ADMIN')")
public class MemberInvitationController {
  private final MemberInvitationService service;

  public MemberInvitationController(MemberInvitationService service) {
    this.service = service;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CreatedResponse create(@Valid @RequestBody CreateRequest request, HttpServletRequest http) {
    return service.create(request, clientIp(http));
  }

  @GetMapping
  public List<PendingInvite> pending() {
    return service.pending();
  }

  @PostMapping("/{id}/resend")
  public CreatedResponse resend(@PathVariable Long id, HttpServletRequest http) {
    return service.resend(id, clientIp(http));
  }

  private static String clientIp(HttpServletRequest request) {
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
    return request.getRemoteAddr();
  }
}
