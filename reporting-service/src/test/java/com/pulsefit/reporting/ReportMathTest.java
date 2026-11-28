package com.pulsefit.reporting;

import static org.junit.jupiter.api.Assertions.*;

import com.pulsefit.reporting.client.ReportClients.*;
import com.pulsefit.reporting.service.ReportMath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportMathTest {

  @Test
  void revenueCountsSuccessfulPaymentsOnceAndIgnoresFailuresAndRefunds() {
    OffsetDateTime today = OffsetDateTime.now();
    List<PaymentView> rows =
        List.of(
            new PaymentView(1L, new BigDecimal("20.00"), "sim-1", "SUCCESS", today),
            new PaymentView(2L, new BigDecimal("20.00"), "sim-1", "SUCCESS", today),
            new PaymentView(3L, new BigDecimal("15.00"), "sim-2", "FAILED", today),
            new PaymentView(4L, new BigDecimal("30.00"), "sim-3", "REFUNDED", today),
            new PaymentView(5L, new BigDecimal("5.00"), "sim-4", "SUCCESS", today.minusDays(40)));
    Map<String, Object> report = ReportMath.revenue(rows, null, null);
    assertEquals(new BigDecimal("25.00"), report.get("total"));
    assertEquals(1L, report.get("failedPayments"));
    assertEquals(1L, report.get("refundedPayments"));
    assertEquals(2L, report.get("successfulPayments"));
  }

  @Test
  void unavailableIsDistinctFromZeroInTheServiceContract() {
    Map<String, Object> empty = ReportMath.members(List.of());
    assertEquals(0, empty.get("total"));
    assertFalse(empty.containsKey("available"));
  }

  @Test
  void analyticsOverviewCalculatesKpisAndComparisonsCorrectly() {
    OffsetDateTime now = OffsetDateTime.now();
    LocalDate today = now.toLocalDate();

    List<MemberView> members = List.of(
        new MemberView(1L, "Alice", "alice@example.com", "123", today.minusYears(25), "ACTIVE", now.minusDays(2)),
        new MemberView(2L, "Bob", "bob@example.com", "456", today.minusYears(30), "INACTIVE", now.minusDays(40))
    );

    List<SubscriptionView> subs = List.of(
        new SubscriptionView(1L, 1L, 100L, "ACTIVE", today.minusDays(5), today.plusDays(25)),
        new SubscriptionView(2L, 2L, 200L, "EXPIRED", today.minusDays(60), today.minusDays(30))
    );

    List<PlanView> plans = List.of(
        new PlanView(100L, "Annual Pro", 365, new BigDecimal("499.00"), "Full access", true),
        new PlanView(200L, "Monthly", 30, new BigDecimal("49.00"), "Basic access", true)
    );

    List<AttendanceView> attendance = List.of(
        new AttendanceView(1L, 1L, 10L, now.minusHours(2), "GRANTED"),
        new AttendanceView(2L, 2L, 10L, now.minusHours(1), "DENIED")
    );

    List<PaymentView> payments = List.of(
        new PaymentView(1L, 1L, 1L, new BigDecimal("100.00"), "CARD", "tx-1", "SUCCESS", now.minusDays(1), false),
        new PaymentView(2L, 2L, 2L, new BigDecimal("50.00"), "UPI", "tx-2", "FAILED", now.minusDays(1), false)
    );

    List<FacilityView> facilities = List.of(
        new FacilityView(10L, "Downtown Club", "Central", 100, "06:00 - 22:00", "ACTIVE")
    );

    List<TrainerView> trainers = List.of(
        new TrainerView(1L, "John Trainer", "CrossFit", 5, 10L, "Full-time", "ACTIVE")
    );

    Map<String, Object> result = ReportMath.analyticsOverview(
        members, subs, plans, attendance, payments, facilities, trainers,
        today.minusDays(7), today, null
    );

    assertNotNull(result);
    assertTrue(result.containsKey("kpis"));
    @SuppressWarnings("unchecked")
    Map<String, Object> kpis = (Map<String, Object>) result.get("kpis");
    assertEquals(2L, kpis.get("totalMembers"));
    assertEquals(1L, kpis.get("activeMembers"));
    assertEquals(1L, kpis.get("activeSubscriptions"));
    assertEquals(1L, kpis.get("totalFacilities"));
    assertEquals(1L, kpis.get("totalTrainers"));

    assertTrue(result.containsKey("monthlyRevenue"));
    assertTrue(result.containsKey("planPopularity"));
    assertTrue(result.containsKey("peakHours"));
    assertTrue(result.containsKey("recentPayments"));
  }

  @Test
  void analyticsMembersComputesAgeDemographicsAndGrowth() {
    OffsetDateTime now = OffsetDateTime.now();
    LocalDate today = now.toLocalDate();

    List<MemberView> members = List.of(
        new MemberView(1L, "Alice", "alice@example.com", "123", today.minusYears(17), "ACTIVE", now.minusDays(5)),
        new MemberView(2L, "Bob", "bob@example.com", "456", today.minusYears(22), "ACTIVE", now.minusDays(10)),
        new MemberView(3L, "Charlie", "charlie@example.com", "789", today.minusYears(32), "ACTIVE", now.minusDays(15)),
        new MemberView(4L, "Diana", "diana@example.com", "012", today.minusYears(45), "INACTIVE", now.minusDays(20)),
        new MemberView(5L, "Evan", "evan@example.com", "345", today.minusYears(60), "ACTIVE", now.minusDays(25)),
        new MemberView(6L, "Fiona", "fiona@example.com", "678", null, "ACTIVE", now.minusDays(30))
    );

    Map<String, Object> result = ReportMath.analyticsMembers(members, today.minusDays(30), today);
    assertNotNull(result);
    @SuppressWarnings("unchecked")
    Map<String, Object> kpis = (Map<String, Object>) result.get("kpis");
    assertEquals(6L, kpis.get("totalMembers"));
    assertEquals(5L, kpis.get("activeMembers"));
    assertEquals(1L, kpis.get("inactiveMembers"));

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> demos = (List<Map<String, Object>>) result.get("ageDemographics");
    assertEquals(6, demos.size()); // Under 18, 18-25, 26-35, 36-50, 50+, Unknown
  }

  @Test
  void analyticsAttendanceComputesHourlyWeekdayAndHeatmap() {
    OffsetDateTime now = OffsetDateTime.now();
    LocalDate today = now.toLocalDate();

    List<AttendanceView> visits = List.of(
        new AttendanceView(1L, 10L, 1L, 100L, now.withHour(8), "GRANTED", null),
        new AttendanceView(2L, 11L, 1L, 100L, now.withHour(8), "GRANTED", null),
        new AttendanceView(3L, 12L, null, 100L, now.withHour(18), "DENIED", "EXPIRED_MEMBERSHIP")
    );

    List<FacilityView> facilities = List.of(
        new FacilityView(100L, "Main Gym", "ACTIVE")
    );

    Map<String, Object> result = ReportMath.analyticsAttendance(visits, facilities, today.minusDays(7), today, null);
    assertNotNull(result);

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> hourly = (List<Map<String, Object>>) result.get("hourlyDistribution");
    assertEquals(24, hourly.size());
    assertEquals(2L, hourly.get(8).get("total"));
    assertEquals(1L, hourly.get(18).get("total"));

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> heatmap = (List<Map<String, Object>>) result.get("heatmap");
    assertEquals(7 * 24, heatmap.size());

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> denialReasons = (List<Map<String, Object>>) result.get("denialReasons");
    assertEquals(1, denialReasons.size());
    assertEquals("EXPIRED_MEMBERSHIP", denialReasons.get(0).get("reason"));
  }
}
