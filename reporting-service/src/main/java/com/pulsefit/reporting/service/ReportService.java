package com.pulsefit.reporting.service;

import com.pulsefit.reporting.client.ReportClients.AttendanceClient;
import com.pulsefit.reporting.client.ReportClients.AttendanceView;
import com.pulsefit.reporting.client.ReportClients.FacilityClient;
import com.pulsefit.reporting.client.ReportClients.FacilityView;
import com.pulsefit.reporting.client.ReportClients.MemberClient;
import com.pulsefit.reporting.client.ReportClients.MemberView;
import com.pulsefit.reporting.client.ReportClients.PaymentClient;
import com.pulsefit.reporting.client.ReportClients.PaymentView;
import com.pulsefit.reporting.client.ReportClients.PlanView;
import com.pulsefit.reporting.client.ReportClients.SubscriptionClient;
import com.pulsefit.reporting.client.ReportClients.SubscriptionView;
import com.pulsefit.reporting.client.ReportClients.TrainerClient;
import com.pulsefit.reporting.client.ReportClients.TrainerView;
import feign.FeignException;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
  private final MemberClient members;
  private final SubscriptionClient subscriptions;
  private final AttendanceClient attendance;
  private final PaymentClient payments;
  private final FacilityClient facilities;
  private final TrainerClient trainers;

  public ReportService(
      MemberClient members,
      SubscriptionClient subscriptions,
      AttendanceClient attendance,
      PaymentClient payments,
      FacilityClient facilities,
      TrainerClient trainers) {
    this.members = members;
    this.subscriptions = subscriptions;
    this.attendance = attendance;
    this.payments = payments;
    this.facilities = facilities;
    this.trainers = trainers;
  }

  // =========================================================================
  // EXISTING METHODS (PRESERVED)
  // =========================================================================

  public Map<String, Object> dashboard(LocalDate from, LocalDate to, Long facilityId) {
    return Map.of(
        "members", memberReport(),
        "subscriptions", subscriptionReport(),
        "attendance", attendanceReport(from, to, facilityId),
        "revenue", revenueReport(from, to),
        "facilities", facilityReport(),
        "trainers", trainerReport());
  }

  public Map<String, Object> memberReport() {
    return section(() -> ReportMath.members(members.all()));
  }

  public Map<String, Object> subscriptionReport() {
    return section(() -> ReportMath.subscriptions(subscriptions.all()));
  }

  public Map<String, Object> attendanceReport(LocalDate from, LocalDate to, Long facilityId) {
    return section(() -> ReportMath.attendance(attendance.all(), from, to, facilityId));
  }

  public Map<String, Object> revenueReport(LocalDate from, LocalDate to) {
    return section(() -> ReportMath.revenue(payments.all(), from, to));
  }

  public Map<String, Object> facilityReport() {
    return section(() -> ReportMath.facilities(facilities.all()));
  }

  public Map<String, Object> paymentReport(LocalDate from, LocalDate to) {
    return revenueReport(from, to);
  }

  public Map<String, Object> trainerReport() {
    return section(() -> ReportMath.trainers(trainers.all()));
  }

  // =========================================================================
  // NEW ADMIN ANALYTICS METHODS
  // =========================================================================

  public Map<String, Object> analyticsOverview(LocalDate from, LocalDate to, Long facilityId) {
    return section(() -> {
      List<MemberView> mems = safeGet(members::all, List.of());
      List<SubscriptionView> subs = safeGet(subscriptions::all, List.of());
      List<PlanView> plans = safeGet(subscriptions::plans, List.of());
      List<AttendanceView> att = safeGet(attendance::all, List.of());
      List<PaymentView> pays = safeGet(payments::all, List.of());
      List<FacilityView> facs = safeGet(facilities::all, List.of());
      List<TrainerView> trns = safeGet(trainers::all, List.of());

      return ReportMath.analyticsOverview(mems, subs, plans, att, pays, facs, trns, from, to, facilityId);
    });
  }

  public Map<String, Object> analyticsRevenue(LocalDate from, LocalDate to) {
    return section(() -> {
      List<PaymentView> pays = payments.all();
      List<PlanView> plans = safeGet(subscriptions::plans, List.of());
      List<SubscriptionView> subs = safeGet(subscriptions::all, List.of());
      return ReportMath.analyticsRevenue(pays, plans, subs, from, to);
    });
  }

  public Map<String, Object> analyticsMembers(LocalDate from, LocalDate to) {
    return section(() -> ReportMath.analyticsMembers(members.all(), from, to));
  }

  public Map<String, Object> analyticsSubscriptions(LocalDate from, LocalDate to) {
    return section(() -> {
      List<SubscriptionView> subs = subscriptions.all();
      List<PlanView> plans = safeGet(subscriptions::plans, List.of());
      return ReportMath.analyticsSubscriptions(subs, plans, from, to);
    });
  }

  public Map<String, Object> analyticsAttendance(LocalDate from, LocalDate to, Long facilityId) {
    return section(() -> {
      List<AttendanceView> att = attendance.all();
      List<FacilityView> facs = safeGet(facilities::all, List.of());
      return ReportMath.analyticsAttendance(att, facs, from, to, facilityId);
    });
  }

  public Map<String, Object> analyticsTrainers(Long facilityId) {
    return section(() -> {
      List<TrainerView> trns = trainers.all();
      List<FacilityView> facs = safeGet(facilities::all, List.of());
      Map<Long, Integer> assignments = new HashMap<>();
      for (TrainerView t : trns) {
        if (t.id() != null) {
          try {
            var assignedMembers = trainers.trainerMembers(t.id());
            assignments.put(t.id(), assignedMembers != null ? assignedMembers.size() : 0);
          } catch (Exception ignored) {
            assignments.put(t.id(), 0);
          }
        }
      }
      return ReportMath.analyticsTrainers(trns, facs, assignments, facilityId);
    });
  }

  public Map<String, Object> analyticsFacilities(LocalDate from, LocalDate to) {
    return section(() -> {
      List<FacilityView> facs = facilities.all();
      List<AttendanceView> att = safeGet(attendance::all, List.of());
      List<TrainerView> trns = safeGet(trainers::all, List.of());
      return ReportMath.analyticsFacilities(facs, att, trns, from, to);
    });
  }

  // =========================================================================
  // UTILITIES
  // =========================================================================

  private <T> T safeGet(Supplier<T> loader, T fallback) {
    try {
      T val = loader.get();
      return val != null ? val : fallback;
    } catch (Exception e) {
      return fallback;
    }
  }

  private Map<String, Object> section(Supplier<Map<String, Object>> loader) {
    try {
      return Map.of("available", true, "data", loader.get());
    } catch (FeignException ex) {
      return Map.of("available", false, "error", "Upstream service is unavailable");
    } catch (RuntimeException ex) {
      return Map.of("available", false, "error", "Report data could not be loaded: " + (ex.getMessage() != null ? ex.getMessage() : "Internal error"));
    }
  }
}
