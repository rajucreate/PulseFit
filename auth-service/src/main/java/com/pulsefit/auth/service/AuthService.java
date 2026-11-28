package com.pulsefit.auth.service;

import com.pulsefit.auth.client.MemberServiceClient;
import com.pulsefit.auth.client.RegisterMemberRequest;
import com.pulsefit.auth.client.TrainerBootstrapClient;
import com.pulsefit.auth.dto.*;
import com.pulsefit.auth.exception.*;
import com.pulsefit.auth.model.Role;
import com.pulsefit.auth.model.User;
import com.pulsefit.auth.repository.UserRepository;
import com.pulsefit.auth.security.JwtTokenProvider;
import feign.FeignException;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenProvider jwtTokenProvider;
  private final MemberServiceClient memberServiceClient;
  private final TrainerBootstrapClient trainerBootstrapClient;
  private final AuditLogService auditLogService;

  public AuthService(
      UserRepository userRepository,
      PasswordEncoder passwordEncoder,
      JwtTokenProvider jwtTokenProvider,
      MemberServiceClient memberServiceClient,
      TrainerBootstrapClient trainerBootstrapClient,
      AuditLogService auditLogService) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.jwtTokenProvider = jwtTokenProvider;
    this.memberServiceClient = memberServiceClient;
    this.trainerBootstrapClient = trainerBootstrapClient;
    this.auditLogService = auditLogService;
  }

  @Transactional
  public AuthResponse register(RegisterRequest request, String ipAddress) {
    String username = request.username().trim();
    String phone = request.phone().trim();
    String email = blankToNull(request.email());
    String fullName = request.fullName().trim();
    String auditId = email != null ? email : username;

    if (userRepository.existsByUsernameIgnoreCase(username)) {
      throw failRegister(auditId, ipAddress, "Username is already taken");
    }
    if (userRepository.existsByPhone(phone)) {
      throw failRegister(auditId, ipAddress, "Phone number is already registered");
    }
    if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
      throw failRegister(auditId, ipAddress, "Email is already registered");
    }

    com.pulsefit.auth.client.MemberDto member;
    try {
      member =
          memberServiceClient.registerMember(
              new RegisterMemberRequest(
                  fullName,
                  email,
                  phone,
                  request.dateOfBirth(),
                  blankToNull(request.gender()),
                  request.heightCm(),
                  request.weightKg()));
    } catch (FeignException ex) {
      String message = ex.contentUTF8();
      if (message != null && message.toLowerCase().contains("phone")) {
        throw failRegister(auditId, ipAddress, "Phone number is already registered");
      }
      if (message != null && message.toLowerCase().contains("email")) {
        throw failRegister(auditId, ipAddress, "Email is already registered");
      }
      throw new ServiceUnavailableException("Member profile could not be created. Try again shortly.");
    }

    String[] names = splitName(fullName);
    User user =
        new User(
            email,
            passwordEncoder.encode(request.password()),
            names[0],
            names[1],
            Role.MEMBER,
            member.id());
    user.setUsername(username);
    user.setPhone(phone);
    userRepository.save(user);
    assignTrainee(user);

    auditLogService.log(
        user.getId(),
        auditId,
        ipAddress,
        "REGISTER",
        user.getId(),
        username,
        "Member account registered",
        "SUCCESS",
        null);
    return new AuthResponse(
        jwtTokenProvider.generateToken(user),
        "Bearer",
        jwtTokenProvider.getExpirationSeconds(),
        toSummary(user));
  }

  private ConflictException failRegister(String auditId, String ipAddress, String reason) {
    auditLogService.log(
        null, auditId, ipAddress, "REGISTER", null, auditId, reason, "FAILURE", reason);
    return new ConflictException(reason);
  }

  @Transactional
  public AuthResponse login(LoginRequest request, String ipAddress) {
    User user = findLoginUser(request.email()).orElse(null);

    if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      auditLogService.log(
          null, request.email(), ipAddress, "LOGIN",
          user != null ? user.getId() : null, request.email(),
          "Invalid credentials login attempt", "FAILURE", "Invalid email or password");
      throw new UnauthorizedException("Invalid email or password");
    }

    if (!user.isEnabled()) {
      auditLogService.log(
          user.getId(), user.getEmail(), ipAddress, "LOGIN",
          user.getId(), user.getEmail(),
          "Disabled account login attempt", "FAILURE", "Account disabled");
      throw new ForbiddenException("Account is disabled. Please contact administrator.");
    }

    assignTrainee(user);
    String token = jwtTokenProvider.generateToken(user);
    auditLogService.log(
        user.getId(), user.getEmail(), ipAddress, "LOGIN",
        user.getId(), user.getEmail(),
        "User logged in successfully", "SUCCESS", null);

    return new AuthResponse(
        token, "Bearer", jwtTokenProvider.getExpirationSeconds(), toSummary(user));
  }

  @Transactional
  public void logout(Long userId, String email, String ipAddress) {
    if (userId == null) return;
    userRepository.incrementTokenVersion(userId);
    auditLogService.log(
        userId, email, ipAddress, "LOGOUT",
        userId, email,
        "Token invalidated / logged out", "SUCCESS", null);
  }

  @Transactional(readOnly = true)
  public UserSummary getCurrentUser(Long userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    return toSummary(user);
  }

  @Transactional(readOnly = true)
  public AuthResponse refresh(Long userId, String email, String ipAddress) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    if (!user.isEnabled()) {
      throw new ForbiddenException("Account is disabled. Please contact administrator.");
    }
    String token = jwtTokenProvider.generateToken(user);
    auditLogService.log(
        user.getId(),
        email == null ? user.getEmail() : email,
        ipAddress,
        "TOKEN_REFRESH",
        user.getId(),
        user.getEmail(),
        "Access token refreshed",
        "SUCCESS",
        null);
    return new AuthResponse(
        token, "Bearer", jwtTokenProvider.getExpirationSeconds(), toSummary(user));
  }

  private void assignTrainee(User user) {
    if (user == null || user.getRole() != Role.MEMBER || user.getMemberId() == null) {
      return;
    }
    try {
      trainerBootstrapClient.autoAssign(new TrainerBootstrapClient.AssignRequest(user.getMemberId()));
    } catch (RuntimeException ex) {
      auditLogService.log(
          user.getId(),
          user.getEmail(),
          null,
          "TRAINER_ASSIGN",
          user.getMemberId(),
          String.valueOf(user.getMemberId()),
          "Automatic trainee assignment skipped",
          "FAILURE",
          ex.getMessage());
    }
  }

  private Optional<User> findLoginUser(String identifier) {
    String value = identifier == null ? "" : identifier.trim();
    Optional<User> byEmail = userRepository.findByEmail(value);
    if (byEmail.isPresent()) return byEmail;
    Optional<User> byUsername = userRepository.findByUsernameIgnoreCase(value);
    if (byUsername.isPresent()) return byUsername;
    return userRepository.findByPhone(value);
  }

  private static String blankToNull(String value) {
    if (value == null || value.isBlank()) return null;
    return value.trim();
  }

  private static String[] splitName(String fullName) {
    int space = fullName.indexOf(' ');
    if (space < 0) return new String[] {fullName, fullName};
    String first = fullName.substring(0, space).trim();
    String last = fullName.substring(space + 1).trim();
    if (last.isEmpty()) last = first;
    return new String[] {first, last};
  }

  public UserSummary toSummary(User user) {
    return new UserSummary(
        user.getId(),
        user.getEmail(),
        user.getFirstName(),
        user.getLastName(),
        user.getRole(),
        user.getMemberId(),
        user.isEnabled(),
        user.getTokenVersion());
  }
}

