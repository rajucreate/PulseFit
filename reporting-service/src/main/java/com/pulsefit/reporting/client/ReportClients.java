package com.pulsefit.reporting.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

public class ReportClients {
  @FeignClient(name = "MEMBER-SERVICE")
  public interface MemberClient {
    @GetMapping("/api/members")
    List<MemberView> all();
  }

  @FeignClient(name = "SUBSCRIPTION-SERVICE")
  public interface SubscriptionClient {
    @GetMapping("/api/subscriptions")
    List<SubscriptionView> all();

    @GetMapping("/api/plans")
    List<PlanView> plans();
  }

  @FeignClient(name = "ATTENDANCE-SERVICE")
  public interface AttendanceClient {
    @GetMapping("/api/attendance")
    List<AttendanceView> all();
  }

  @FeignClient(name = "PAYMENT-SERVICE")
  public interface PaymentClient {
    @GetMapping("/api/payments")
    List<PaymentView> all();
  }

  @FeignClient(name = "FACILITY-SERVICE")
  public interface FacilityClient {
    @GetMapping("/api/facilities")
    List<FacilityView> all();
  }

  @FeignClient(name = "TRAINER-SERVICE")
  public interface TrainerClient {
    @GetMapping("/api/trainers")
    List<TrainerView> all();

    @GetMapping("/api/trainers/{trainerId}/members")
    List<TrainerAssignmentView> trainerMembers(@PathVariable("trainerId") Long trainerId);
  }

  public record MemberView(
      Long id,
      String name,
      String email,
      String contact,
      LocalDate dateOfBirth,
      String status,
      OffsetDateTime createdAt) {
    public MemberView(Long id, String status) {
      this(id, null, null, null, null, status, null);
    }
  }

  public record SubscriptionView(
      Long id,
      Long memberId,
      Long planId,
      String status,
      LocalDate startDate,
      LocalDate expiryDate) {
    public SubscriptionView(Long id, String status, LocalDate startDate, LocalDate expiryDate) {
      this(id, null, null, status, startDate, expiryDate);
    }
  }

  public record PlanView(
      Long id,
      String planName,
      Integer durationInDays,
      BigDecimal price,
      String description,
      boolean active) {}

  public record AttendanceView(
      Long id,
      Long memberId,
      Long subscriptionId,
      Long facilityId,
      OffsetDateTime checkInTime,
      String accessStatus,
      String denialReason) {
    public AttendanceView(Long id, Long memberId, Long facilityId, OffsetDateTime checkInTime, String accessStatus) {
      this(id, memberId, null, facilityId, checkInTime, accessStatus, null);
    }
  }

  public record PaymentView(
      Long id,
      Long memberId,
      Long subscriptionId,
      BigDecimal amount,
      String paymentMethod,
      String transactionId,
      String paymentStatus,
      OffsetDateTime paymentDate,
      boolean simulated) {
    public PaymentView(Long id, BigDecimal amount, String transactionId, String paymentStatus, OffsetDateTime paymentDate) {
      this(id, null, null, amount, "CARD", transactionId, paymentStatus, paymentDate, true);
    }
  }

  public record FacilityView(
      Long id,
      String name,
      String address,
      String location,
      String contact,
      String operatingHours,
      Integer capacity,
      String status) {
    public FacilityView(Long id, String name, String status) {
      this(id, name, null, null, null, null, null, status);
    }

    public FacilityView(Long id, String name, String location, Integer capacity, String operatingHours, String status) {
      this(id, name, null, location, null, operatingHours, capacity, status);
    }
  }

  public record TrainerView(
      Long id,
      String name,
      String specialization,
      Integer experienceYears,
      Long facilityId,
      String availability,
      String status) {
    public TrainerView(Long id, String status) {
      this(id, null, null, null, null, null, status);
    }
  }

  public record TrainerAssignmentView(
      Long id,
      Long trainerId,
      Long memberId,
      OffsetDateTime assignedAt) {}
}
