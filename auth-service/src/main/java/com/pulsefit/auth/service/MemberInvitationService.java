package com.pulsefit.auth.service;

import com.pulsefit.auth.client.MemberServiceClient;
import com.pulsefit.auth.client.RegisterMemberRequest;
import com.pulsefit.auth.client.TrainerBootstrapClient;
import com.pulsefit.auth.dto.MemberInvitationDtos.CreateRequest;
import com.pulsefit.auth.dto.MemberInvitationDtos.CreatedResponse;
import com.pulsefit.auth.dto.MemberInvitationDtos.PendingInvite;
import com.pulsefit.auth.exception.ConflictException;
import com.pulsefit.auth.exception.ResourceNotFoundException;
import com.pulsefit.auth.exception.ServiceUnavailableException;
import com.pulsefit.auth.model.Role;
import com.pulsefit.auth.model.User;
import com.pulsefit.auth.repository.UserRepository;
import feign.FeignException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberInvitationService {
  static final String SUBJECT = "Welcome to our GYM facility";

  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final MemberServiceClient members;
  private final TrainerBootstrapClient trainers;
  private final ClubMailer mailer;
  private final AuditLogService audit;

  public MemberInvitationService(
      UserRepository users,
      PasswordEncoder passwordEncoder,
      MemberServiceClient members,
      TrainerBootstrapClient trainers,
      ClubMailer mailer,
      AuditLogService audit) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.members = members;
    this.trainers = trainers;
    this.mailer = mailer;
    this.audit = audit;
  }

  @Transactional
  public CreatedResponse create(CreateRequest request, String ipAddress) {
    String username = request.username().trim();
    String phone = request.phone().trim();
    String email = request.email().trim();
    String fullName = request.fullName().trim();
    if (users.existsByUsernameIgnoreCase(username)) {
      throw conflict(email, ipAddress, "Username is already taken");
    }
    if (users.existsByPhone(phone)) {
      throw conflict(email, ipAddress, "Phone number is already registered");
    }
    if (users.existsByEmailIgnoreCase(email)) {
      throw conflict(email, ipAddress, "Email is already registered");
    }

    String password = InitialCredentials.password(username, phone);
    com.pulsefit.auth.client.MemberDto member;
    try {
      member =
          members.registerMember(
              new RegisterMemberRequest(
                  fullName,
                  email,
                  phone,
                  null,
                  null,
                  request.heightCm(),
                  request.weightKg()));
    } catch (FeignException ex) {
      String body = ex.contentUTF8() == null ? "" : ex.contentUTF8().toLowerCase();
      if (body.contains("phone")) throw conflict(email, ipAddress, "Phone number is already registered");
      if (body.contains("email")) throw conflict(email, ipAddress, "Email is already registered");
      throw new ServiceUnavailableException("Member profile could not be created. Try again shortly.");
    }

    String[] names = splitName(fullName);
    User user =
        new User(email, passwordEncoder.encode(password), names[0], names[1], Role.MEMBER, member.id());
    user.setUsername(username);
    user.setPhone(phone);
    user.setMustChangePassword(true);
    user.setInitialPasswordExpiresAt(LocalDateTime.now().plusHours(72));
    users.save(user);
    assignTrainee(user);
    boolean sent = sendWelcome(email, username, password);
    audit.log(
        user.getId(),
        email,
        ipAddress,
        "MEMBER_INVITE",
        user.getId(),
        username,
        sent ? "Member invited and email sent" : "Member invited but email was not sent",
        "SUCCESS",
        null);
    return new CreatedResponse(
        user.getId(),
        username,
        email,
        sent,
        sent
            ? "Invitation email sent."
            : "The member account was saved, but the email could not be sent. Use Resend invite.");
  }

  @Transactional(readOnly = true)
  public List<PendingInvite> pending() {
    return users.findByRoleAndMustChangePasswordTrueOrderByCreatedAtDesc(Role.MEMBER).stream()
        .map(
            user ->
                new PendingInvite(
                    user.getId(),
                    user.getUsername(),
                    (user.getFirstName() + " " + user.getLastName()).trim(),
                    user.getEmail(),
                    user.getPhone(),
                    user.getInitialPasswordExpiresAt()))
        .toList();
  }

  @Transactional
  public CreatedResponse resend(Long userId, String ipAddress) {
    User user =
        users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Member invitation was not found"));
    if (!user.isMustChangePassword()) {
      throw new ConflictException("This member has already changed the initial password.");
    }
    String password = InitialCredentials.password(user.getUsername(), user.getPhone());
    user.setInitialPasswordExpiresAt(LocalDateTime.now().plusHours(72));
    user.setFailedLoginAttempts(0);
    user.setLockedUntil(null);
    users.save(user);
    boolean sent = sendWelcome(user.getEmail(), user.getUsername(), password);
    audit.log(
        user.getId(),
        user.getEmail(),
        ipAddress,
        "MEMBER_INVITE_RESEND",
        user.getId(),
        user.getUsername(),
        sent ? "Invitation resent" : "Invitation resend email was not sent",
        "SUCCESS",
        null);
    return new CreatedResponse(
        user.getId(),
        user.getUsername(),
        user.getEmail(),
        sent,
        sent
            ? "Invitation email sent. The 72-hour sign-in period has restarted."
            : "The 72-hour sign-in period has restarted, but the email could not be sent. Try Resend invite again.");
  }

  private boolean sendWelcome(String email, String username, String password) {
    String text =
        "Welcome to our GYM facility. Here are your credentials:\n"
            + "Username: "
            + username
            + "\n"
            + "Password: "
            + password
            + "\n"
            + "Please log in and reset your password.";
    try {
      mailer.send(email, SUBJECT, text);
      return true;
    } catch (RuntimeException ex) {
      return false;
    }
  }

  private void assignTrainee(User user) {
    if (user.getMemberId() == null) return;
    try {
      trainers.autoAssign(new TrainerBootstrapClient.AssignRequest(user.getMemberId()));
    } catch (RuntimeException ex) {
      audit.log(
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

  private ConflictException conflict(String email, String ipAddress, String reason) {
    audit.log(null, email, ipAddress, "MEMBER_INVITE", null, email, reason, "FAILURE", reason);
    return new ConflictException(reason);
  }

  private static String[] splitName(String fullName) {
    int space = fullName.indexOf(' ');
    if (space < 0) return new String[] {fullName, fullName};
    String first = fullName.substring(0, space).trim();
    String last = fullName.substring(space + 1).trim();
    if (last.isEmpty()) last = first;
    return new String[] {first, last};
  }
}
