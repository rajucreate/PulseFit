package com.pulsefit.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.pulsefit.auth.client.MemberDto;
import com.pulsefit.auth.client.MemberServiceClient;
import com.pulsefit.auth.client.TrainerBootstrapClient;
import com.pulsefit.auth.dto.MemberInvitationDtos.CreateRequest;
import com.pulsefit.auth.dto.MemberInvitationDtos.CreatedResponse;
import com.pulsefit.auth.exception.ConflictException;
import com.pulsefit.auth.model.Role;
import com.pulsefit.auth.model.User;
import com.pulsefit.auth.repository.AuditLogRepository;
import com.pulsefit.auth.repository.UserRepository;
import com.pulsefit.auth.service.AuditLogService;
import com.pulsefit.auth.service.ClubMailer;
import com.pulsefit.auth.service.InitialCredentials;
import com.pulsefit.auth.service.MemberInvitationService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class MemberInvitationServiceTest {
  @Mock private UserRepository users;
  @Mock private MemberServiceClient members;
  @Mock private TrainerBootstrapClient trainers;
  @Mock private ClubMailer mailer;
  @Mock private AuditLogRepository auditLogRepository;

  private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
  private MemberInvitationService service;

  @BeforeEach
  void setUp() {
    service =
        new MemberInvitationService(
            users, encoder, members, trainers, mailer, new AuditLogService(auditLogRepository));
  }

  @Test
  void passwordUsesFirstFourOfUsernameAndLastFourOfPhone() {
    assertEquals("raju3210", InitialCredentials.password("raju", "9876543210"));
    assertEquals("raju3210", InitialCredentials.password("rajucreate", "9876543210"));
  }

  @Test
  void createStoresHashAndDoesNotReturnPassword() {
    when(members.registerMember(any()))
        .thenReturn(new MemberDto(4L, "Raju", "raju@pulsefit.com", "9876543210", LocalDate.now(), "ACTIVE", OffsetDateTime.now()));
    when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    CreatedResponse created = service.create(request(), "127.0.0.1");

    assertTrue(created.emailSent());
    assertFalse(created.message().contains("raju3210"));
    verify(mailer).send(eq("raju@pulsefit.com"), eq("Welcome to our GYM facility"), contains("Password: raju3210"));
    verify(users).save(argThat(user ->
        user.getRole() == Role.MEMBER
            && user.isMustChangePassword()
            && encoder.matches("raju3210", user.getPasswordHash())
            && !"raju3210".equals(user.getPasswordHash())));
  }

  @Test
  void duplicateUsernameIsRejected() {
    when(users.existsByUsernameIgnoreCase("raju")).thenReturn(true);
    ConflictException ex = assertThrows(ConflictException.class, () -> service.create(request(), "127.0.0.1"));
    assertEquals("Username is already taken", ex.getMessage());
    verify(members, never()).registerMember(any());
  }

  @Test
  void emailFailureKeepsTheAccount() {
    when(members.registerMember(any()))
        .thenReturn(new MemberDto(4L, "Raju", "raju@pulsefit.com", "9876543210", null, "ACTIVE", OffsetDateTime.now()));
    when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    doThrow(new IllegalStateException("SMTP is not configured")).when(mailer).send(any(), any(), any());

    CreatedResponse created = service.create(request(), "127.0.0.1");

    assertFalse(created.emailSent());
    assertTrue(created.message().contains("could not be sent"));
    verify(users).save(any(User.class));
  }

  private static CreateRequest request() {
    return new CreateRequest(
        "raju", "Raju Kumar", "raju@pulsefit.com", "9876543210", new BigDecimal("175"), new BigDecimal("70"));
  }
}
