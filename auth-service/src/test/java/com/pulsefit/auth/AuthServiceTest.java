package com.pulsefit.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.pulsefit.auth.client.MemberDto;
import com.pulsefit.auth.client.MemberServiceClient;
import com.pulsefit.auth.client.TrainerBootstrapClient;
import com.pulsefit.auth.dto.*;
import com.pulsefit.auth.exception.*;
import com.pulsefit.auth.model.Role;
import com.pulsefit.auth.model.User;
import com.pulsefit.auth.repository.UserRepository;
import com.pulsefit.auth.security.JwtTokenProvider;
import com.pulsefit.auth.service.AuditLogService;
import com.pulsefit.auth.service.AuthService;
import feign.FeignException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private MemberServiceClient memberServiceClient;
  @Mock private TrainerBootstrapClient trainerBootstrapClient;
  @Mock private com.pulsefit.auth.repository.AuditLogRepository auditLogRepository;

  private JwtTokenProvider jwtTokenProvider;
  private AuditLogService auditLogService;
  private AuthService authService;

  @BeforeEach
  void setUp() {
    jwtTokenProvider = new JwtTokenProvider(new org.springframework.core.io.DefaultResourceLoader());
    org.springframework.test.util.ReflectionTestUtils.setField(jwtTokenProvider, "privateKeyPath", "classpath:jwt-private-test.pem");
    org.springframework.test.util.ReflectionTestUtils.setField(jwtTokenProvider, "publicKeyPath", "classpath:jwt-public.pem");
    org.springframework.test.util.ReflectionTestUtils.setField(jwtTokenProvider, "issuer", "pulsefit-auth-service");
    org.springframework.test.util.ReflectionTestUtils.setField(jwtTokenProvider, "audience", "pulsefit-api");
    org.springframework.test.util.ReflectionTestUtils.setField(jwtTokenProvider, "expirationMinutes", 15L);
    jwtTokenProvider.init();

    auditLogService = new AuditLogService(auditLogRepository);
    authService =
        new AuthService(
            userRepository, passwordEncoder, jwtTokenProvider, memberServiceClient, trainerBootstrapClient, auditLogService);
  }

  @Test
  void register_CreatesAccountAndHashesPassword() {
    RegisterRequest req =
        new RegisterRequest(
            "ada_fit",
            "Ada Lovelace",
            "9876543210",
            "ada@pulsefit.com",
            LocalDate.of(1990, 1, 1),
            "FEMALE",
            new BigDecimal("170"),
            new BigDecimal("60"),
            "Password123!");
    when(userRepository.existsByUsernameIgnoreCase("ada_fit")).thenReturn(false);
    when(userRepository.existsByPhone("9876543210")).thenReturn(false);
    when(userRepository.existsByEmailIgnoreCase("ada@pulsefit.com")).thenReturn(false);
    when(passwordEncoder.encode("Password123!")).thenReturn("hashed");
    when(memberServiceClient.registerMember(any()))
        .thenReturn(
            new MemberDto(
                9L,
                "Ada Lovelace",
                "ada@pulsefit.com",
                "9876543210",
                LocalDate.of(1990, 1, 1),
                "ACTIVE",
                OffsetDateTime.now()));
    when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
      User saved = invocation.getArgument(0);
      saved.setId(3L);
      return saved;
    });

    AuthResponse response = authService.register(req, "127.0.0.1");

    assertEquals(Role.MEMBER, response.user().role());
    assertEquals(9L, response.user().memberId());
    verify(passwordEncoder).encode("Password123!");
    verify(userRepository).save(argThat(user -> "hashed".equals(user.getPasswordHash()) && "ada_fit".equals(user.getUsername())));
  }

  @Test
  void register_DuplicateUsernameRejected() {
    RegisterRequest req =
        new RegisterRequest(
            "ada_fit",
            "Ada Lovelace",
            "9876543210",
            null,
            LocalDate.of(1990, 1, 1),
            null,
            new BigDecimal("170"),
            new BigDecimal("60"),
            "Password123!");
    when(userRepository.existsByUsernameIgnoreCase("ada_fit")).thenReturn(true);

    assertThrows(ConflictException.class, () -> authService.register(req, "127.0.0.1"));
    verify(userRepository, never()).save(any());
    verify(memberServiceClient, never()).registerMember(any());
  }

  @Test
  void register_DuplicatePhoneRejected() {
    RegisterRequest req =
        new RegisterRequest(
            "ada_fit",
            "Ada Lovelace",
            "9876543210",
            null,
            LocalDate.of(1990, 1, 1),
            null,
            new BigDecimal("170"),
            new BigDecimal("60"),
            "Password123!");
    when(userRepository.existsByUsernameIgnoreCase("ada_fit")).thenReturn(false);
    when(userRepository.existsByPhone("9876543210")).thenReturn(true);

    ConflictException ex = assertThrows(ConflictException.class, () -> authService.register(req, "127.0.0.1"));
    assertEquals("Phone number is already registered", ex.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void login_Success() {
    LoginRequest req = new LoginRequest("user@pulsefit.com", "Password123!");
    User user = new User("user@pulsefit.com", "hashed_pw", "John", "Doe", Role.MEMBER, 50L);
    user.setId(10L);

    when(userRepository.findByEmail("user@pulsefit.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Password123!", "hashed_pw")).thenReturn(true);

    AuthResponse resp = authService.login(req, "127.0.0.1");
    assertNotNull(resp);
    assertNotNull(resp.accessToken());
  }

  @Test
  void login_WrongPassword_ThrowsUnauthorized() {
    LoginRequest req = new LoginRequest("user@pulsefit.com", "WrongPassword");
    User user = new User("user@pulsefit.com", "hashed_pw", "John", "Doe", Role.MEMBER, 50L);

    when(userRepository.findByEmail("user@pulsefit.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("WrongPassword", "hashed_pw")).thenReturn(false);

    assertThrows(UnauthorizedException.class, () -> authService.login(req, "127.0.0.1"));
  }

  @Test
  void login_FifthFailureLocksTheAccount() {
    LoginRequest req = new LoginRequest("user@pulsefit.com", "WrongPassword");
    User user = new User("user@pulsefit.com", "hashed_pw", "John", "Doe", Role.MEMBER, 50L);
    when(userRepository.findByEmail("user@pulsefit.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("WrongPassword", "hashed_pw")).thenReturn(false);

    for (int i = 0; i < 4; i++) {
      assertThrows(UnauthorizedException.class, () -> authService.login(req, "127.0.0.1"));
    }
    UnauthorizedException locked = assertThrows(UnauthorizedException.class, () -> authService.login(req, "127.0.0.1"));
    assertEquals("Too many failed attempts. Try again later.", locked.getMessage());
    assertEquals(5, user.getFailedLoginAttempts());
  }

  @Test
  void login_ExpiredInitialPasswordIsRejected() {
    LoginRequest req = new LoginRequest("user@pulsefit.com", "Password123!");
    User user = new User("user@pulsefit.com", "hashed_pw", "John", "Doe", Role.MEMBER, 50L);
    user.setMustChangePassword(true);
    user.setInitialPasswordExpiresAt(java.time.LocalDateTime.now().minusHours(1));
    when(userRepository.findByEmail("user@pulsefit.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Password123!", "hashed_pw")).thenReturn(true);

    ForbiddenException ex = assertThrows(ForbiddenException.class, () -> authService.login(req, "127.0.0.1"));
    assertTrue(ex.getMessage().contains("expired"));
  }

  @Test
  void changePassword_RejectsTheInitialPasswordAndThenAcceptsANewOne() {
    org.springframework.security.crypto.password.PasswordEncoder real =
        new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4);
    User user = new User("user@pulsefit.com", real.encode("raju3210"), "Raju", "Kumar", Role.MEMBER, 4L);
    user.setId(8L);
    user.setUsername("raju");
    user.setMustChangePassword(true);
    when(userRepository.findById(8L)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(any(), any())).thenAnswer(invocation -> real.matches(invocation.getArgument(0), invocation.getArgument(1)));
    when(passwordEncoder.encode(any())).thenAnswer(invocation -> real.encode(invocation.getArgument(0)));

    assertThrows(
        BadRequestException.class,
        () -> authService.changePassword(8L, new PasswordChangeRequest("raju3210", "raju3210", "raju3210")));

    authService.changePassword(8L, new PasswordChangeRequest("raju3210", "Newpass12", "Newpass12"));
    assertFalse(user.isMustChangePassword());
    assertTrue(real.matches("Newpass12", user.getPasswordHash()));
    assertFalse(real.matches("raju3210", user.getPasswordHash()));
  }

  @Test
  void login_DisabledAccount_ThrowsForbidden() {
    LoginRequest req = new LoginRequest("disabled@pulsefit.com", "Password123!");
    User user = new User("disabled@pulsefit.com", "hashed_pw", "Disabled", "User", Role.MEMBER, 50L);
    user.setEnabled(false);

    when(userRepository.findByEmail("disabled@pulsefit.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Password123!", "hashed_pw")).thenReturn(true);

    assertThrows(ForbiddenException.class, () -> authService.login(req, "127.0.0.1"));
  }

  @Test
  void refresh_IssuesNewAccessToken() {
    User user = new User("user@pulsefit.com", "hashed_pw", "John", "Doe", Role.MEMBER, 50L);
    user.setId(10L);
    when(userRepository.findById(10L)).thenReturn(Optional.of(user));

    AuthResponse resp = authService.refresh(10L, "user@pulsefit.com", "127.0.0.1");
    assertNotNull(resp.accessToken());
    assertEquals("Bearer", resp.tokenType());
    assertEquals(50L, resp.user().memberId());
  }

  @Test
  void logout_IncrementsTokenVersion() {
    authService.logout(10L, "user@pulsefit.com", "127.0.0.1");
    verify(userRepository, times(1)).incrementTokenVersion(10L);
  }
}

