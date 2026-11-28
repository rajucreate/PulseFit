package com.pulsefit.reporting.service;

import com.pulsefit.reporting.client.ReportClients.AttendanceView;
import com.pulsefit.reporting.client.ReportClients.FacilityView;
import com.pulsefit.reporting.client.ReportClients.MemberView;
import com.pulsefit.reporting.client.ReportClients.PaymentView;
import com.pulsefit.reporting.client.ReportClients.PlanView;
import com.pulsefit.reporting.client.ReportClients.SubscriptionView;
import com.pulsefit.reporting.client.ReportClients.TrainerView;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;

public final class ReportMath {
  private ReportMath() {}

  // =========================================================================
  // PRESERVED EXISTING METHODS (Used by existing /api/reports/** endpoints)
  // =========================================================================

  public static Map<String, Object> members(List<MemberView> rows) {
    if (rows == null) rows = List.of();
    long active = rows.stream().filter(row -> "ACTIVE".equalsIgnoreCase(row.status())).count();
    long inactive = rows.size() - active;
    return Map.of("total", rows.size(), "active", active, "inactive", inactive);
  }

  public static Map<String, Object> subscriptions(List<SubscriptionView> rows) {
    if (rows == null) rows = List.of();
    long active = countStatus(rows, "ACTIVE");
    long expired = countStatus(rows, "EXPIRED");
    long cancelled = countStatus(rows, "CANCELLED");
    return Map.of("total", rows.size(), "active", active, "expired", expired, "cancelled", cancelled);
  }

  public static Map<String, Object> attendance(List<AttendanceView> rows, LocalDate from, LocalDate to, Long facilityId) {
    if (rows == null) rows = List.of();
    List<AttendanceView> filtered =
        rows.stream()
            .filter(row -> facilityId == null || facilityId.equals(row.facilityId()))
            .filter(row -> inRange(row.checkInTime() == null ? null : row.checkInTime().toLocalDate(), from, to))
            .toList();
    long granted = filtered.stream().filter(row -> "GRANTED".equalsIgnoreCase(row.accessStatus())).count();
    long denied = filtered.stream().filter(row -> "DENIED".equalsIgnoreCase(row.accessStatus())).count();
    LocalDate today = LocalDate.now();
    long todayCount =
        filtered.stream()
            .filter(row -> row.checkInTime() != null && today.equals(row.checkInTime().toLocalDate()))
            .count();
    Map<Long, long[]> byFacility = new LinkedHashMap<>();
    for (AttendanceView row : filtered) {
      if (row.facilityId() == null) continue;
      long[] bucket = byFacility.computeIfAbsent(row.facilityId(), key -> new long[2]);
      if ("GRANTED".equalsIgnoreCase(row.accessStatus())) bucket[0] += 1;
      else bucket[1] += 1;
    }
    List<Map<String, Object>> facilities = new ArrayList<>();
    byFacility.forEach(
        (id, counts) ->
            facilities.add(Map.of("facilityId", id, "granted", counts[0], "denied", counts[1])));
    return Map.of(
        "total", filtered.size(),
        "today", todayCount,
        "granted", granted,
        "denied", denied,
        "byFacility", facilities);
  }

  public static Map<String, Object> revenue(List<PaymentView> rows, LocalDate from, LocalDate to) {
    if (rows == null) rows = List.of();
    Map<String, PaymentView> unique = new LinkedHashMap<>();
    for (PaymentView row : rows) {
      if (row.transactionId() != null) unique.putIfAbsent(row.transactionId(), row);
      else if (row.id() != null) unique.putIfAbsent("id-" + row.id(), row);
    }
    BigDecimal total = BigDecimal.ZERO;
    BigDecimal today = BigDecimal.ZERO;
    BigDecimal month = BigDecimal.ZERO;
    long success = 0;
    long failed = 0;
    long refunded = 0;
    LocalDate now = LocalDate.now();
    YearMonth thisMonth = YearMonth.from(now);
    List<Map<String, Object>> daily = new ArrayList<>();
    Map<LocalDate, BigDecimal> byDay = new LinkedHashMap<>();
    for (PaymentView row : unique.values()) {
      String status = row.paymentStatus() == null ? "" : row.paymentStatus();
      LocalDate day = row.paymentDate() == null ? null : row.paymentDate().toLocalDate();
      if ("FAILED".equalsIgnoreCase(status)) {
        failed += 1;
        continue;
      }
      if ("REFUNDED".equalsIgnoreCase(status)) {
        refunded += 1;
        continue;
      }
      if (!"SUCCESS".equalsIgnoreCase(status) || row.amount() == null) continue;
      if (!inRange(day, from, to)) continue;
      success += 1;
      total = total.add(row.amount());
      if (day != null && day.equals(now)) today = today.add(row.amount());
      if (day != null && YearMonth.from(day).equals(thisMonth)) month = month.add(row.amount());
      if (day != null) byDay.merge(day, row.amount(), BigDecimal::add);
    }
    byDay.forEach((day, amount) -> daily.add(Map.of("date", day.toString(), "amount", amount)));
    return Map.of(
        "total", total,
        "today", today,
        "month", month,
        "successfulPayments", success,
        "failedPayments", failed,
        "refundedPayments", refunded,
        "daily", daily);
  }

  public static Map<String, Object> facilities(List<FacilityView> rows) {
    if (rows == null) rows = List.of();
    long active = rows.stream().filter(row -> "ACTIVE".equalsIgnoreCase(row.status())).count();
    return Map.of("total", rows.size(), "active", active, "inactive", rows.size() - active);
  }

  public static Map<String, Object> trainers(List<TrainerView> rows) {
    if (rows == null) rows = List.of();
    long active = rows.stream().filter(row -> "ACTIVE".equalsIgnoreCase(row.status())).count();
    return Map.of("total", rows.size(), "active", active, "inactive", rows.size() - active);
  }

  // =========================================================================
  // NEW COMPREHENSIVE ADMIN ANALYTICS METHODS
  // =========================================================================

  /**
   * Executive Overview Aggregation
   */
  public static Map<String, Object> analyticsOverview(
      List<MemberView> members,
      List<SubscriptionView> subscriptions,
      List<PlanView> plans,
      List<AttendanceView> attendance,
      List<PaymentView> payments,
      List<FacilityView> facilities,
      List<TrainerView> trainers,
      LocalDate from,
      LocalDate to,
      Long facilityId) {

    members = members != null ? members : List.of();
    subscriptions = subscriptions != null ? subscriptions : List.of();
    plans = plans != null ? plans : List.of();
    attendance = attendance != null ? attendance : List.of();
    payments = payments != null ? payments : List.of();
    facilities = facilities != null ? facilities : List.of();
    trainers = trainers != null ? trainers : List.of();

    LocalDate now = LocalDate.now();
    LocalDate effectiveTo = to != null ? to : now;
    LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(29);
    long days = ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1;
    LocalDate prevFrom = effectiveFrom.minusDays(days);
    LocalDate prevTo = effectiveFrom.minusDays(1);

    // Filter attendance by facility if provided
    List<AttendanceView> filteredAtt = attendance.stream()
        .filter(a -> facilityId == null || facilityId.equals(a.facilityId()))
        .toList();

    // 1. Members KPI & Growth
    long totalMembers = members.size();
    long activeMembers = members.stream().filter(m -> "ACTIVE".equalsIgnoreCase(m.status())).count();
    long newMembersInPeriod = members.stream()
        .filter(m -> m.createdAt() != null && inRange(m.createdAt().toLocalDate(), from, to))
        .count();
    long prevNewMembers = members.stream()
        .filter(m -> m.createdAt() != null && inRange(m.createdAt().toLocalDate(), prevFrom, prevTo))
        .count();
    Map<String, Object> memberGrowthKpi = computeKpi("New Members", newMembersInPeriod, prevNewMembers);

    // 2. Subscriptions KPI
    long activeSubscriptions = countStatus(subscriptions, "ACTIVE");
    long expiredSubscriptions = countStatus(subscriptions, "EXPIRED");
    long cancelledSubscriptions = countStatus(subscriptions, "CANCELLED");

    // 3. Revenue KPI & Trends
    Map<String, PaymentView> uniquePayments = getUniquePayments(payments);
    BigDecimal totalRevenueAllTime = BigDecimal.ZERO;
    BigDecimal periodRevenue = BigDecimal.ZERO;
    BigDecimal prevPeriodRevenue = BigDecimal.ZERO;
    long successCount = 0;
    long failedCount = 0;
    long refundedCount = 0;

    for (PaymentView p : uniquePayments.values()) {
      String status = p.paymentStatus() == null ? "" : p.paymentStatus();
      LocalDate pDate = p.paymentDate() == null ? null : p.paymentDate().toLocalDate();
      if ("FAILED".equalsIgnoreCase(status)) { failedCount++; continue; }
      if ("REFUNDED".equalsIgnoreCase(status)) { refundedCount++; continue; }
      if (!"SUCCESS".equalsIgnoreCase(status) || p.amount() == null) continue;

      totalRevenueAllTime = totalRevenueAllTime.add(p.amount());
      if (inRange(pDate, from, to)) {
        periodRevenue = periodRevenue.add(p.amount());
        successCount++;
      }
      if (inRange(pDate, prevFrom, prevTo)) {
        prevPeriodRevenue = prevPeriodRevenue.add(p.amount());
      }
    }
    Map<String, Object> revenueKpi = computeKpi("Revenue", periodRevenue.doubleValue(), prevPeriodRevenue.doubleValue());

    // 4. Attendance KPI
    long periodAttendance = filteredAtt.stream()
        .filter(a -> inRange(a.checkInTime() == null ? null : a.checkInTime().toLocalDate(), from, to))
        .count();
    long prevPeriodAttendance = filteredAtt.stream()
        .filter(a -> inRange(a.checkInTime() == null ? null : a.checkInTime().toLocalDate(), prevFrom, prevTo))
        .count();
    long todayAttendance = filteredAtt.stream()
        .filter(a -> a.checkInTime() != null && now.equals(a.checkInTime().toLocalDate()))
        .count();
    long grantedPeriod = filteredAtt.stream()
        .filter(a -> inRange(a.checkInTime() == null ? null : a.checkInTime().toLocalDate(), from, to))
        .filter(a -> "GRANTED".equalsIgnoreCase(a.accessStatus()))
        .count();
    long deniedPeriod = periodAttendance - grantedPeriod;
    Map<String, Object> attendanceKpi = computeKpi("Attendance", periodAttendance, prevPeriodAttendance);

    // 5. Facilities & Trainers KPI
    long totalFacilities = facilities.size();
    long activeFacilities = facilities.stream().filter(f -> "ACTIVE".equalsIgnoreCase(f.status())).count();
    long totalTrainers = trainers.size();
    long activeTrainers = trainers.stream().filter(t -> "ACTIVE".equalsIgnoreCase(t.status())).count();

    // 6. Monthly Revenue Bar Chart (Last 12 months)
    List<Map<String, Object>> monthlyRevenue = computeMonthlyRevenue(uniquePayments);

    // 7. Revenue by Payment Method Donut
    List<Map<String, Object>> paymentMethods = computePaymentMethods(uniquePayments, from, to);

    // 8. Plan Popularity
    List<Map<String, Object>> planPopularity = computePlanPopularity(subscriptions, plans);

    // 9. Daily Attendance Trend
    List<Map<String, Object>> attendanceDailyTrend = computeDailyAttendanceTrend(filteredAtt, from, to);

    // 10. Peak Hours (0..23)
    List<Map<String, Object>> peakHours = computeHourlyDistribution(filteredAtt, from, to);

    // 11. Attendance by Facility
    List<Map<String, Object>> attendanceByFacility = computeAttendanceByFacility(filteredAtt, facilities, from, to);

    // 12. Recent Activities
    List<Map<String, Object>> recentPayments = computeRecentPayments(uniquePayments, 5);
    List<Map<String, Object>> recentAttendance = computeRecentAttendance(filteredAtt, 5);
    List<Map<String, Object>> recentMembers = computeRecentMembers(members, 5);

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalMembers", totalMembers);
    kpis.put("activeMembers", activeMembers);
    kpis.put("newMembersInPeriod", memberGrowthKpi);
    kpis.put("activeSubscriptions", activeSubscriptions);
    kpis.put("expiredSubscriptions", expiredSubscriptions);
    kpis.put("totalRevenueAllTime", totalRevenueAllTime);
    kpis.put("periodRevenue", revenueKpi);
    kpis.put("todayAttendance", todayAttendance);
    kpis.put("periodAttendance", attendanceKpi);
    kpis.put("grantedCount", grantedPeriod);
    kpis.put("deniedCount", deniedPeriod);
    kpis.put("totalFacilities", totalFacilities);
    kpis.put("activeFacilities", activeFacilities);
    kpis.put("totalTrainers", totalTrainers);
    kpis.put("activeTrainers", activeTrainers);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("kpis", kpis);
    result.put("monthlyRevenue", monthlyRevenue);
    result.put("paymentMethods", paymentMethods);
    result.put("planPopularity", planPopularity);
    result.put("attendanceDailyTrend", attendanceDailyTrend);
    result.put("peakHours", peakHours);
    result.put("attendanceByFacility", attendanceByFacility);
    result.put("recentPayments", recentPayments);
    result.put("recentAttendance", recentAttendance);
    result.put("recentMembers", recentMembers);
    result.put("filterMeta", Map.of(
        "from", effectiveFrom.toString(),
        "to", effectiveTo.toString(),
        "days", days,
        "facilityId", facilityId != null ? facilityId : "all"));

    return result;
  }

  /**
   * Detailed Revenue Analytics Aggregation
   */
  public static Map<String, Object> analyticsRevenue(
      List<PaymentView> payments,
      List<PlanView> plans,
      List<SubscriptionView> subscriptions,
      LocalDate from,
      LocalDate to) {

    payments = payments != null ? payments : List.of();
    plans = plans != null ? plans : List.of();
    subscriptions = subscriptions != null ? subscriptions : List.of();

    Map<String, PaymentView> unique = getUniquePayments(payments);
    LocalDate now = LocalDate.now();
    LocalDate effectiveTo = to != null ? to : now;
    LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(29);
    long days = ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1;
    LocalDate prevFrom = effectiveFrom.minusDays(days);
    LocalDate prevTo = effectiveFrom.minusDays(1);

    BigDecimal totalAllTime = BigDecimal.ZERO;
    BigDecimal periodRevenue = BigDecimal.ZERO;
    BigDecimal prevPeriodRevenue = BigDecimal.ZERO;
    long successCount = 0;
    long failedCount = 0;
    long refundedCount = 0;

    Map<LocalDate, BigDecimal> dailyMap = new TreeMap<>();
    Map<String, Long> statusCounts = new LinkedHashMap<>();
    statusCounts.put("SUCCESS", 0L);
    statusCounts.put("FAILED", 0L);
    statusCounts.put("REFUNDED", 0L);
    statusCounts.put("PENDING", 0L);

    for (PaymentView p : unique.values()) {
      String status = p.paymentStatus() == null ? "PENDING" : p.paymentStatus().toUpperCase();
      LocalDate day = p.paymentDate() == null ? null : p.paymentDate().toLocalDate();

      if (inRange(day, from, to)) {
        statusCounts.merge(status, 1L, Long::sum);
      }

      if ("FAILED".equalsIgnoreCase(status)) {
        if (inRange(day, from, to)) failedCount++;
        continue;
      }
      if ("REFUNDED".equalsIgnoreCase(status)) {
        if (inRange(day, from, to)) refundedCount++;
        continue;
      }
      if (!"SUCCESS".equalsIgnoreCase(status) || p.amount() == null) continue;

      totalAllTime = totalAllTime.add(p.amount());
      if (inRange(day, from, to)) {
        periodRevenue = periodRevenue.add(p.amount());
        successCount++;
        if (day != null) dailyMap.merge(day, p.amount(), BigDecimal::add);
      }
      if (inRange(day, prevFrom, prevTo)) {
        prevPeriodRevenue = prevPeriodRevenue.add(p.amount());
      }
    }

    BigDecimal avgTransactionValue = successCount > 0
        ? periodRevenue.divide(BigDecimal.valueOf(successCount), 2, RoundingMode.HALF_UP)
        : BigDecimal.ZERO;

    List<Map<String, Object>> dailyTrend = new ArrayList<>();
    dailyMap.forEach((date, amt) -> dailyTrend.add(Map.of("date", date.toString(), "amount", amt)));

    List<Map<String, Object>> monthlyRevenue = computeMonthlyRevenue(unique);
    List<Map<String, Object>> paymentMethods = computePaymentMethods(unique, from, to);

    // Payment Status Distribution
    List<Map<String, Object>> statusDistribution = new ArrayList<>();
    long totalStatusTally = statusCounts.values().stream().mapToLong(Long::longValue).sum();
    statusCounts.forEach((status, count) -> {
      double pct = totalStatusTally > 0 ? (count * 100.0) / totalStatusTally : 0.0;
      statusDistribution.add(Map.of(
          "status", status,
          "count", count,
          "percentage", BigDecimal.valueOf(pct).setScale(1, RoundingMode.HALF_UP).doubleValue()));
    });

    // Revenue by Plan
    Map<Long, PlanView> planMap = new HashMap<>();
    plans.forEach(p -> planMap.put(p.id(), p));
    Map<Long, Long> subPlanMap = new HashMap<>();
    subscriptions.forEach(s -> {
      if (s.id() != null && s.planId() != null) subPlanMap.put(s.id(), s.planId());
    });

    Map<String, BigDecimal> revenueByPlan = new LinkedHashMap<>();
    for (PaymentView p : unique.values()) {
      if (!"SUCCESS".equalsIgnoreCase(p.paymentStatus()) || p.amount() == null) continue;
      LocalDate day = p.paymentDate() == null ? null : p.paymentDate().toLocalDate();
      if (!inRange(day, from, to)) continue;

      String planName = "General / Direct";
      if (p.subscriptionId() != null && subPlanMap.containsKey(p.subscriptionId())) {
        Long pId = subPlanMap.get(p.subscriptionId());
        if (pId != null && planMap.containsKey(pId)) {
          planName = planMap.get(pId).planName();
        }
      }
      revenueByPlan.merge(planName, p.amount(), BigDecimal::add);
    }
    List<Map<String, Object>> planRevenueList = new ArrayList<>();
    revenueByPlan.forEach((name, amt) -> planRevenueList.add(Map.of("planName", name, "amount", amt)));

    // Recent Transactions
    List<Map<String, Object>> recentTransactions = computeRecentPayments(unique, 15);

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalRevenueAllTime", totalAllTime);
    kpis.put("periodRevenue", computeKpi("Period Revenue", periodRevenue.doubleValue(), prevPeriodRevenue.doubleValue()));
    kpis.put("successfulPayments", successCount);
    kpis.put("failedPayments", failedCount);
    kpis.put("refundedPayments", refundedCount);
    kpis.put("averageTransactionValue", avgTransactionValue);

    return Map.of(
        "kpis", kpis,
        "dailyRevenue", dailyTrend,
        "monthlyRevenue", monthlyRevenue,
        "byPaymentMethod", paymentMethods,
        "byPaymentStatus", statusDistribution,
        "byPlan", planRevenueList,
        "recentTransactions", recentTransactions);
  }

  /**
   * Detailed Member Analytics Aggregation
   */
  public static Map<String, Object> analyticsMembers(List<MemberView> members, LocalDate from, LocalDate to) {
    members = members != null ? members : List.of();
    LocalDate now = LocalDate.now();
    LocalDate effectiveTo = to != null ? to : now;
    LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(29);
    long days = ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1;
    LocalDate prevFrom = effectiveFrom.minusDays(days);
    LocalDate prevTo = effectiveFrom.minusDays(1);

    long total = members.size();
    long active = members.stream().filter(m -> "ACTIVE".equalsIgnoreCase(m.status())).count();
    long inactive = total - active;

    long newInPeriod = members.stream()
        .filter(m -> m.createdAt() != null && inRange(m.createdAt().toLocalDate(), from, to))
        .count();
    long prevNew = members.stream()
        .filter(m -> m.createdAt() != null && inRange(m.createdAt().toLocalDate(), prevFrom, prevTo))
        .count();

    double activeRate = total > 0 ? (active * 100.0) / total : 0.0;
    double growthRate = (total - newInPeriod) > 0
        ? (newInPeriod * 100.0) / (total - newInPeriod)
        : (total > 0 ? 100.0 : 0.0);

    // Registration Trend over time
    Map<LocalDate, Long> regMap = new TreeMap<>();
    for (MemberView m : members) {
      if (m.createdAt() != null) {
        LocalDate regDate = m.createdAt().toLocalDate();
        if (inRange(regDate, from, to)) {
          regMap.merge(regDate, 1L, Long::sum);
        }
      }
    }
    List<Map<String, Object>> registrationTrend = new ArrayList<>();
    regMap.forEach((date, count) -> registrationTrend.add(Map.of("date", date.toString(), "count", count)));

    // Age Group Demographics based on dateOfBirth
    Map<String, Long> ageGroups = new LinkedHashMap<>();
    ageGroups.put("Under 18", 0L);
    ageGroups.put("18 - 25", 0L);
    ageGroups.put("26 - 35", 0L);
    ageGroups.put("36 - 50", 0L);
    ageGroups.put("50+", 0L);
    ageGroups.put("Unknown", 0L);

    for (MemberView m : members) {
      if (m.dateOfBirth() == null) {
        ageGroups.merge("Unknown", 1L, Long::sum);
      } else {
        int age = Period.between(m.dateOfBirth(), now).getYears();
        if (age < 18) ageGroups.merge("Under 18", 1L, Long::sum);
        else if (age <= 25) ageGroups.merge("18 - 25", 1L, Long::sum);
        else if (age <= 35) ageGroups.merge("26 - 35", 1L, Long::sum);
        else if (age <= 50) ageGroups.merge("36 - 50", 1L, Long::sum);
        else ageGroups.merge("50+", 1L, Long::sum);
      }
    }
    List<Map<String, Object>> ageDemographics = new ArrayList<>();
    ageGroups.forEach((group, count) -> {
      double pct = total > 0 ? (count * 100.0) / total : 0.0;
      ageDemographics.add(Map.of(
          "bracket", group,
          "count", count,
          "percentage", BigDecimal.valueOf(pct).setScale(1, RoundingMode.HALF_UP).doubleValue()));
    });

    List<Map<String, Object>> recentMembers = computeRecentMembers(members, 15);

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalMembers", total);
    kpis.put("activeMembers", active);
    kpis.put("inactiveMembers", inactive);
    kpis.put("activeRatio", BigDecimal.valueOf(activeRate).setScale(1, RoundingMode.HALF_UP).doubleValue());
    kpis.put("growthRate", BigDecimal.valueOf(growthRate).setScale(1, RoundingMode.HALF_UP).doubleValue());
    kpis.put("newMembers", computeKpi("New Members", newInPeriod, prevNew));

    return Map.of(
        "kpis", kpis,
        "registrationTrend", registrationTrend,
        "ageDemographics", ageDemographics,
        "recentMembers", recentMembers);
  }

  /**
   * Detailed Subscription Analytics Aggregation
   */
  public static Map<String, Object> analyticsSubscriptions(
      List<SubscriptionView> subscriptions,
      List<PlanView> plans,
      LocalDate from,
      LocalDate to) {

    subscriptions = subscriptions != null ? subscriptions : List.of();
    plans = plans != null ? plans : List.of();
    LocalDate now = LocalDate.now();

    long total = subscriptions.size();
    long active = countStatus(subscriptions, "ACTIVE");
    long expired = countStatus(subscriptions, "EXPIRED");
    long cancelled = countStatus(subscriptions, "CANCELLED");
    long pending = countStatus(subscriptions, "PENDING");

    List<Map<String, Object>> planPopularity = computePlanPopularity(subscriptions, plans);

    // Subscription Creation Trend by Start Date
    Map<LocalDate, Long> startMap = new TreeMap<>();
    for (SubscriptionView s : subscriptions) {
      if (s.startDate() != null && inRange(s.startDate(), from, to)) {
        startMap.merge(s.startDate(), 1L, Long::sum);
      }
    }
    List<Map<String, Object>> creationTrend = new ArrayList<>();
    startMap.forEach((date, count) -> creationTrend.add(Map.of("date", date.toString(), "count", count)));

    // Expiration Timeline (For Active Subscriptions)
    long expWithin7 = 0;
    long expWithin30 = 0;
    long expWithin90 = 0;
    long expBeyond90 = 0;

    for (SubscriptionView s : subscriptions) {
      if ("ACTIVE".equalsIgnoreCase(s.status()) && s.expiryDate() != null) {
        long d = ChronoUnit.DAYS.between(now, s.expiryDate());
        if (d >= 0 && d <= 7) expWithin7++;
        else if (d > 7 && d <= 30) expWithin30++;
        else if (d > 30 && d <= 90) expWithin90++;
        else if (d > 90) expBeyond90++;
      }
    }

    List<Map<String, Object>> expiryBrackets = List.of(
        Map.of("bracket", "Within 7 Days", "count", expWithin7),
        Map.of("bracket", "8 - 30 Days", "count", expWithin30),
        Map.of("bracket", "31 - 90 Days", "count", expWithin90),
        Map.of("bracket", "90+ Days", "count", expBeyond90));

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalSubscriptions", total);
    kpis.put("activeSubscriptions", active);
    kpis.put("expiredSubscriptions", expired);
    kpis.put("cancelledSubscriptions", cancelled);
    kpis.put("pendingSubscriptions", pending);
    kpis.put("activeRate", total > 0 ? BigDecimal.valueOf((active * 100.0) / total).setScale(1, RoundingMode.HALF_UP).doubleValue() : 0.0);

    return Map.of(
        "kpis", kpis,
        "planPopularity", planPopularity,
        "creationTrend", creationTrend,
        "expiryTimeline", expiryBrackets);
  }

  /**
   * Detailed Attendance Analytics Aggregation
   */
  public static Map<String, Object> analyticsAttendance(
      List<AttendanceView> attendance,
      List<FacilityView> facilities,
      LocalDate from,
      LocalDate to,
      Long facilityId) {

    attendance = attendance != null ? attendance : List.of();
    facilities = facilities != null ? facilities : List.of();
    LocalDate now = LocalDate.now();

    List<AttendanceView> filtered = attendance.stream()
        .filter(a -> facilityId == null || facilityId.equals(a.facilityId()))
        .filter(a -> inRange(a.checkInTime() == null ? null : a.checkInTime().toLocalDate(), from, to))
        .toList();

    long total = filtered.size();
    long granted = filtered.stream().filter(a -> "GRANTED".equalsIgnoreCase(a.accessStatus())).count();
    long denied = total - granted;
    long todayCount = filtered.stream()
        .filter(a -> a.checkInTime() != null && now.equals(a.checkInTime().toLocalDate()))
        .count();

    double grantRate = total > 0 ? (granted * 100.0) / total : 0.0;

    // Daily Trend
    List<Map<String, Object>> dailyTrend = computeDailyAttendanceTrend(filtered, from, to);

    // Hourly Distribution (0..23)
    List<Map<String, Object>> hourly = computeHourlyDistribution(filtered, from, to);

    // Weekday Distribution (Mon..Sun)
    List<Map<String, Object>> weekday = computeWeekdayDistribution(filtered);

    // 7x24 Attendance Heatmap
    List<Map<String, Object>> heatmap = computeAttendanceHeatmap(filtered);

    // Denial Reason Distribution
    Map<String, Long> denialMap = new LinkedHashMap<>();
    filtered.stream()
        .filter(a -> "DENIED".equalsIgnoreCase(a.accessStatus()))
        .forEach(a -> {
          String reason = a.denialReason() == null || a.denialReason().isBlank() ? "Subscription not active" : a.denialReason();
          denialMap.merge(reason, 1L, Long::sum);
        });
    List<Map<String, Object>> denialReasons = new ArrayList<>();
    denialMap.forEach((reason, count) -> {
      double pct = denied > 0 ? (count * 100.0) / denied : 0.0;
      denialReasons.add(Map.of("reason", reason, "count", count, "percentage", BigDecimal.valueOf(pct).setScale(1, RoundingMode.HALF_UP).doubleValue()));
    });

    // Facility Breakdown
    List<Map<String, Object>> facilityBreakdown = computeAttendanceByFacility(filtered, facilities, from, to);

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalCheckIns", total);
    kpis.put("todayCheckIns", todayCount);
    kpis.put("grantedCheckIns", granted);
    kpis.put("deniedCheckIns", denied);
    kpis.put("grantRate", BigDecimal.valueOf(grantRate).setScale(1, RoundingMode.HALF_UP).doubleValue());

    return Map.of(
        "kpis", kpis,
        "dailyTrend", dailyTrend,
        "hourlyDistribution", hourly,
        "weekdayDistribution", weekday,
        "heatmap", heatmap,
        "denialReasons", denialReasons,
        "byFacility", facilityBreakdown);
  }

  /**
   * Detailed Trainer Analytics Aggregation
   */
  public static Map<String, Object> analyticsTrainers(
      List<TrainerView> trainers,
      List<FacilityView> facilities,
      Map<Long, Integer> assignments,
      Long facilityId) {

    trainers = trainers != null ? trainers : List.of();
    facilities = facilities != null ? facilities : List.of();
    assignments = assignments != null ? assignments : Map.of();

    List<TrainerView> filtered = trainers.stream()
        .filter(t -> facilityId == null || facilityId.equals(t.facilityId()))
        .toList();

    long total = filtered.size();
    long active = filtered.stream().filter(t -> "ACTIVE".equalsIgnoreCase(t.status())).count();
    long inactive = total - active;

    // Specialization Distribution
    Map<String, Long> specMap = new LinkedHashMap<>();
    filtered.forEach(t -> {
      String spec = t.specialization() == null || t.specialization().isBlank() ? "General Fitness" : t.specialization();
      specMap.merge(spec, 1L, Long::sum);
    });
    List<Map<String, Object>> specializations = new ArrayList<>();
    specMap.forEach((spec, count) -> {
      double pct = total > 0 ? (count * 100.0) / total : 0.0;
      specializations.add(Map.of("specialization", spec, "count", count, "percentage", BigDecimal.valueOf(pct).setScale(1, RoundingMode.HALF_UP).doubleValue()));
    });

    // Facility Mapping
    Map<Long, String> facNames = new HashMap<>();
    facilities.forEach(f -> facNames.put(f.id(), f.name()));

    Map<String, Long> facilityTrainers = new LinkedHashMap<>();
    filtered.forEach(t -> {
      String facName = t.facilityId() != null && facNames.containsKey(t.facilityId())
          ? facNames.get(t.facilityId())
          : (t.facilityId() != null ? "Facility " + t.facilityId() : "Unassigned");
      facilityTrainers.merge(facName, 1L, Long::sum);
    });
    List<Map<String, Object>> byFacility = new ArrayList<>();
    facilityTrainers.forEach((fac, count) -> byFacility.add(Map.of("facility", fac, "count", count)));

    // Experience Brackets
    long exp02 = 0, exp35 = 0, exp610 = 0, exp10Plus = 0;
    for (TrainerView t : filtered) {
      int exp = t.experienceYears() != null ? t.experienceYears() : 0;
      if (exp <= 2) exp02++;
      else if (exp <= 5) exp35++;
      else if (exp <= 10) exp610++;
      else exp10Plus++;
    }
    List<Map<String, Object>> expBrackets = List.of(
        Map.of("bracket", "0 - 2 Years", "count", exp02),
        Map.of("bracket", "3 - 5 Years", "count", exp35),
        Map.of("bracket", "6 - 10 Years", "count", exp610),
        Map.of("bracket", "10+ Years", "count", exp10Plus));

    // Trainer Roster & Workload Summary
    List<Map<String, Object>> trainerRoster = new ArrayList<>();
    int totalAssignedMembers = 0;
    for (TrainerView t : filtered) {
      int assigned = assignments.getOrDefault(t.id(), 0);
      totalAssignedMembers += assigned;
      String facName = t.facilityId() != null && facNames.containsKey(t.facilityId())
          ? facNames.get(t.facilityId())
          : (t.facilityId() != null ? "Facility #" + t.facilityId() : "—");
      trainerRoster.add(Map.of(
          "id", t.id(),
          "name", t.name() != null ? t.name() : "Trainer #" + t.id(),
          "specialization", t.specialization() != null ? t.specialization() : "General",
          "experienceYears", t.experienceYears() != null ? t.experienceYears() : 0,
          "facility", facName,
          "availability", t.availability() != null ? t.availability() : "Standard",
          "status", t.status() != null ? t.status() : "ACTIVE",
          "assignedMembers", assigned));
    }

    double avgWorkload = total > 0 ? (double) totalAssignedMembers / total : 0.0;

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalTrainers", total);
    kpis.put("activeTrainers", active);
    kpis.put("inactiveTrainers", inactive);
    kpis.put("totalAssignedMembers", totalAssignedMembers);
    kpis.put("averageWorkload", BigDecimal.valueOf(avgWorkload).setScale(1, RoundingMode.HALF_UP).doubleValue());

    return Map.of(
        "kpis", kpis,
        "specializations", specializations,
        "byFacility", byFacility,
        "experienceBrackets", expBrackets,
        "trainerRoster", trainerRoster);
  }

  /**
   * Detailed Facility Analytics Aggregation
   */
  public static Map<String, Object> analyticsFacilities(
      List<FacilityView> facilities,
      List<AttendanceView> attendance,
      List<TrainerView> trainers,
      LocalDate from,
      LocalDate to) {

    facilities = facilities != null ? facilities : List.of();
    attendance = attendance != null ? attendance : List.of();
    trainers = trainers != null ? trainers : List.of();

    long total = facilities.size();
    long active = facilities.stream().filter(f -> "ACTIVE".equalsIgnoreCase(f.status())).count();
    long inactive = total - active;

    List<AttendanceView> filteredAtt = attendance.stream()
        .filter(a -> inRange(a.checkInTime() == null ? null : a.checkInTime().toLocalDate(), from, to))
        .toList();

    long totalVisits = filteredAtt.size();

    Map<Long, Long> visitsPerFacility = new HashMap<>();
    Map<Long, Long> grantedPerFacility = new HashMap<>();
    for (AttendanceView a : filteredAtt) {
      if (a.facilityId() != null) {
        visitsPerFacility.merge(a.facilityId(), 1L, Long::sum);
        if ("GRANTED".equalsIgnoreCase(a.accessStatus())) {
          grantedPerFacility.merge(a.facilityId(), 1L, Long::sum);
        }
      }
    }

    Map<Long, Long> trainersPerFacility = new HashMap<>();
    for (TrainerView t : trainers) {
      if (t.facilityId() != null && "ACTIVE".equalsIgnoreCase(t.status())) {
        trainersPerFacility.merge(t.facilityId(), 1L, Long::sum);
      }
    }

    List<Map<String, Object>> comparison = new ArrayList<>();
    for (FacilityView f : facilities) {
      long vCount = visitsPerFacility.getOrDefault(f.id(), 0L);
      long gCount = grantedPerFacility.getOrDefault(f.id(), 0L);
      long tCount = trainersPerFacility.getOrDefault(f.id(), 0L);
      int cap = f.capacity() != null ? f.capacity() : 0;
      double share = totalVisits > 0 ? (vCount * 100.0) / totalVisits : 0.0;
      double grantPct = vCount > 0 ? (gCount * 100.0) / vCount : 0.0;

      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", f.id());
      item.put("name", f.name());
      item.put("location", f.location() != null ? f.location() : "—");
      item.put("capacity", cap);
      item.put("status", f.status());
      item.put("operatingHours", f.operatingHours() != null ? f.operatingHours() : "Standard");
      item.put("totalVisits", vCount);
      item.put("grantedVisits", gCount);
      item.put("grantRate", BigDecimal.valueOf(grantPct).setScale(1, RoundingMode.HALF_UP).doubleValue());
      item.put("activeTrainers", tCount);
      item.put("attendanceShare", BigDecimal.valueOf(share).setScale(1, RoundingMode.HALF_UP).doubleValue());
      comparison.add(item);
    }

    // Location Breakdown
    Map<String, Long> locMap = new LinkedHashMap<>();
    facilities.forEach(f -> {
      String loc = f.location() != null && !f.location().isBlank() ? f.location() : "Main District";
      locMap.merge(loc, 1L, Long::sum);
    });
    List<Map<String, Object>> byLocation = new ArrayList<>();
    locMap.forEach((loc, count) -> byLocation.add(Map.of("location", loc, "facilityCount", count)));

    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("totalFacilities", total);
    kpis.put("activeFacilities", active);
    kpis.put("inactiveFacilities", inactive);
    kpis.put("totalPeriodVisits", totalVisits);

    return Map.of(
        "kpis", kpis,
        "facilityComparison", comparison,
        "locationDistribution", byLocation);
  }

  // =========================================================================
  // HELPER METHODS
  // =========================================================================

  private static Map<String, Object> computeKpi(String label, double current, double previous) {
    double changePct = 0.0;
    String trend = "neutral";
    if (previous == 0.0) {
      if (current > 0.0) { changePct = 100.0; trend = "positive"; }
      else if (current < 0.0) { changePct = -100.0; trend = "negative"; }
    } else {
      changePct = ((current - previous) / Math.abs(previous)) * 100.0;
      changePct = BigDecimal.valueOf(changePct).setScale(1, RoundingMode.HALF_UP).doubleValue();
      trend = changePct > 0 ? "positive" : (changePct < 0 ? "negative" : "neutral");
    }
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("value", current);
    map.put("previous", previous);
    map.put("changePct", changePct);
    map.put("trend", trend);
    return map;
  }

  private static Map<String, PaymentView> getUniquePayments(List<PaymentView> rows) {
    Map<String, PaymentView> unique = new LinkedHashMap<>();
    for (PaymentView row : rows) {
      if (row.transactionId() != null) unique.putIfAbsent(row.transactionId(), row);
      else if (row.id() != null) unique.putIfAbsent("id-" + row.id(), row);
    }
    return unique;
  }

  private static List<Map<String, Object>> computeMonthlyRevenue(Map<String, PaymentView> uniquePayments) {
    Map<YearMonth, BigDecimal> monthMap = new TreeMap<>();
    YearMonth nowMonth = YearMonth.now();
    for (int i = 11; i >= 0; i--) {
      monthMap.put(nowMonth.minusMonths(i), BigDecimal.ZERO);
    }
    for (PaymentView p : uniquePayments.values()) {
      if (!"SUCCESS".equalsIgnoreCase(p.paymentStatus()) || p.amount() == null || p.paymentDate() == null) continue;
      YearMonth ym = YearMonth.from(p.paymentDate());
      if (monthMap.containsKey(ym)) {
        monthMap.merge(ym, p.amount(), BigDecimal::add);
      }
    }
    List<Map<String, Object>> list = new ArrayList<>();
    monthMap.forEach((ym, amt) -> list.add(Map.of("month", ym.toString(), "amount", amt)));
    return list;
  }

  private static List<Map<String, Object>> computePaymentMethods(
      Map<String, PaymentView> uniquePayments, LocalDate from, LocalDate to) {
    Map<String, BigDecimal> methodAmounts = new LinkedHashMap<>();
    Map<String, Long> methodCounts = new LinkedHashMap<>();
    BigDecimal totalSuccessAmt = BigDecimal.ZERO;

    for (PaymentView p : uniquePayments.values()) {
      if (!"SUCCESS".equalsIgnoreCase(p.paymentStatus()) || p.amount() == null) continue;
      LocalDate day = p.paymentDate() == null ? null : p.paymentDate().toLocalDate();
      if (!inRange(day, from, to)) continue;

      String method = p.paymentMethod() == null ? "Simulated Card" : formatMethod(p.paymentMethod());
      methodAmounts.merge(method, p.amount(), BigDecimal::add);
      methodCounts.merge(method, 1L, Long::sum);
      totalSuccessAmt = totalSuccessAmt.add(p.amount());
    }

    List<Map<String, Object>> result = new ArrayList<>();
    final BigDecimal finalTotal = totalSuccessAmt;
    methodAmounts.forEach((method, amt) -> {
      long count = methodCounts.getOrDefault(method, 0L);
      double pct = finalTotal.compareTo(BigDecimal.ZERO) > 0
          ? amt.multiply(BigDecimal.valueOf(100)).divide(finalTotal, 1, RoundingMode.HALF_UP).doubleValue()
          : 0.0;
      result.add(Map.of(
          "method", method,
          "amount", amt,
          "count", count,
          "percentage", pct));
    });
    return result;
  }

  private static String formatMethod(String raw) {
    String upper = raw.toUpperCase();
    if (upper.contains("UPI")) return "UPI";
    if (upper.contains("CARD")) return "Credit / Debit Card";
    if (upper.contains("CASH")) return "Cash";
    if (upper.contains("NET")) return "Net Banking";
    return raw;
  }

  private static List<Map<String, Object>> computePlanPopularity(
      List<SubscriptionView> subscriptions, List<PlanView> plans) {
    Map<Long, PlanView> planMap = new HashMap<>();
    plans.forEach(p -> planMap.put(p.id(), p));

    Map<Long, Long> counts = new HashMap<>();
    for (SubscriptionView s : subscriptions) {
      if (s.planId() != null) {
        counts.merge(s.planId(), 1L, Long::sum);
      }
    }
    long totalSubsWithPlan = counts.values().stream().mapToLong(Long::longValue).sum();

    List<Map<String, Object>> list = new ArrayList<>();
    counts.forEach((planId, count) -> {
      PlanView plan = planMap.get(planId);
      String name = plan != null ? plan.planName() : "Plan #" + planId;
      BigDecimal price = plan != null ? plan.price() : BigDecimal.ZERO;
      double pct = totalSubsWithPlan > 0 ? (count * 100.0) / totalSubsWithPlan : 0.0;
      list.add(Map.of(
          "planId", planId,
          "planName", name,
          "count", count,
          "price", price,
          "percentage", BigDecimal.valueOf(pct).setScale(1, RoundingMode.HALF_UP).doubleValue()));
    });
    list.sort((a, b) -> Long.compare((Long) b.get("count"), (Long) a.get("count")));
    return list;
  }

  private static List<Map<String, Object>> computeDailyAttendanceTrend(
      List<AttendanceView> attendance, LocalDate from, LocalDate to) {
    Map<LocalDate, long[]> dayMap = new TreeMap<>();
    for (AttendanceView a : attendance) {
      if (a.checkInTime() == null) continue;
      LocalDate d = a.checkInTime().toLocalDate();
      if (!inRange(d, from, to)) continue;
      long[] counts = dayMap.computeIfAbsent(d, k -> new long[2]);
      if ("GRANTED".equalsIgnoreCase(a.accessStatus())) counts[0]++;
      else counts[1]++;
    }
    List<Map<String, Object>> list = new ArrayList<>();
    dayMap.forEach((date, c) -> list.add(Map.of(
        "date", date.toString(),
        "total", c[0] + c[1],
        "granted", c[0],
        "denied", c[1])));
    return list;
  }

  private static List<Map<String, Object>> computeHourlyDistribution(
      List<AttendanceView> attendance, LocalDate from, LocalDate to) {
    long[][] hours = new long[24][2];
    for (AttendanceView a : attendance) {
      if (a.checkInTime() == null) continue;
      LocalDate d = a.checkInTime().toLocalDate();
      if (!inRange(d, from, to)) continue;
      int h = a.checkInTime().getHour();
      if ("GRANTED".equalsIgnoreCase(a.accessStatus())) hours[h][0]++;
      else hours[h][1]++;
    }
    List<Map<String, Object>> list = new ArrayList<>();
    for (int h = 0; h < 24; h++) {
      list.add(Map.of(
          "hour", h,
          "hourLabel", String.format("%02d:00", h),
          "total", hours[h][0] + hours[h][1],
          "granted", hours[h][0],
          "denied", hours[h][1]));
    }
    return list;
  }

  private static List<Map<String, Object>> computeWeekdayDistribution(List<AttendanceView> attendance) {
    long[][] weekdays = new long[7][2];
    for (AttendanceView a : attendance) {
      if (a.checkInTime() == null) continue;
      int dayIndex = a.checkInTime().getDayOfWeek().getValue() - 1; // 0 = Mon, 6 = Sun
      if ("GRANTED".equalsIgnoreCase(a.accessStatus())) weekdays[dayIndex][0]++;
      else weekdays[dayIndex][1]++;
    }
    List<Map<String, Object>> list = new ArrayList<>();
    for (int i = 0; i < 7; i++) {
      DayOfWeek dow = DayOfWeek.of(i + 1);
      list.add(Map.of(
          "dayIndex", i + 1,
          "day", dow.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
          "dayShort", dow.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
          "total", weekdays[i][0] + weekdays[i][1],
          "granted", weekdays[i][0],
          "denied", weekdays[i][1]));
    }
    return list;
  }

  private static List<Map<String, Object>> computeAttendanceHeatmap(List<AttendanceView> attendance) {
    long[][] matrix = new long[7][24]; // Day x Hour
    for (AttendanceView a : attendance) {
      if (a.checkInTime() == null) continue;
      int dayIdx = a.checkInTime().getDayOfWeek().getValue() - 1; // 0 = Mon, 6 = Sun
      int h = a.checkInTime().getHour();
      matrix[dayIdx][h]++;
    }
    List<Map<String, Object>> cells = new ArrayList<>();
    for (int day = 0; day < 7; day++) {
      DayOfWeek dow = DayOfWeek.of(day + 1);
      String dayShort = dow.getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
      for (int h = 0; h < 24; h++) {
        cells.add(Map.of(
            "dayIndex", day + 1,
            "day", dayShort,
            "hour", h,
            "hourLabel", String.format("%02d:00", h),
            "count", matrix[day][h]));
      }
    }
    return cells;
  }

  private static List<Map<String, Object>> computeAttendanceByFacility(
      List<AttendanceView> attendance, List<FacilityView> facilities, LocalDate from, LocalDate to) {
    Map<Long, String> facNames = new HashMap<>();
    facilities.forEach(f -> facNames.put(f.id(), f.name()));

    Map<Long, long[]> counts = new LinkedHashMap<>();
    for (AttendanceView a : attendance) {
      if (a.facilityId() == null) continue;
      LocalDate d = a.checkInTime() == null ? null : a.checkInTime().toLocalDate();
      if (!inRange(d, from, to)) continue;
      long[] c = counts.computeIfAbsent(a.facilityId(), k -> new long[2]);
      if ("GRANTED".equalsIgnoreCase(a.accessStatus())) c[0]++;
      else c[1]++;
    }

    List<Map<String, Object>> list = new ArrayList<>();
    counts.forEach((facId, c) -> {
      String name = facNames.getOrDefault(facId, "Facility #" + facId);
      list.add(Map.of(
          "facilityId", facId,
          "facilityName", name,
          "total", c[0] + c[1],
          "granted", c[0],
          "denied", c[1]));
    });
    list.sort((a, b) -> Long.compare((Long) b.get("total"), (Long) a.get("total")));
    return list;
  }

  private static List<Map<String, Object>> computeRecentPayments(Map<String, PaymentView> unique, int limit) {
    List<PaymentView> sorted = new ArrayList<>(unique.values());
    sorted.sort((a, b) -> {
      if (a.paymentDate() == null && b.paymentDate() == null) return 0;
      if (a.paymentDate() == null) return 1;
      if (b.paymentDate() == null) return -1;
      return b.paymentDate().compareTo(a.paymentDate());
    });
    List<Map<String, Object>> list = new ArrayList<>();
    for (int i = 0; i < Math.min(limit, sorted.size()); i++) {
      PaymentView p = sorted.get(i);
      list.add(Map.of(
          "id", p.id() != null ? p.id() : 0L,
          "transactionId", p.transactionId() != null ? p.transactionId() : "—",
          "amount", p.amount() != null ? p.amount() : BigDecimal.ZERO,
          "paymentMethod", p.paymentMethod() != null ? p.paymentMethod() : "Card",
          "status", p.paymentStatus() != null ? p.paymentStatus() : "SUCCESS",
          "paymentDate", p.paymentDate() != null ? p.paymentDate().toString() : "—"));
    }
    return list;
  }

  private static List<Map<String, Object>> computeRecentAttendance(List<AttendanceView> attendance, int limit) {
    List<AttendanceView> sorted = new ArrayList<>(attendance);
    sorted.sort((a, b) -> {
      if (a.checkInTime() == null && b.checkInTime() == null) return 0;
      if (a.checkInTime() == null) return 1;
      if (b.checkInTime() == null) return -1;
      return b.checkInTime().compareTo(a.checkInTime());
    });
    List<Map<String, Object>> list = new ArrayList<>();
    for (int i = 0; i < Math.min(limit, sorted.size()); i++) {
      AttendanceView a = sorted.get(i);
      list.add(Map.of(
          "id", a.id() != null ? a.id() : 0L,
          "memberId", a.memberId() != null ? a.memberId() : 0L,
          "facilityId", a.facilityId() != null ? a.facilityId() : 0L,
          "checkInTime", a.checkInTime() != null ? a.checkInTime().toString() : "—",
          "accessStatus", a.accessStatus() != null ? a.accessStatus() : "UNKNOWN",
          "denialReason", a.denialReason() != null ? a.denialReason() : ""));
    }
    return list;
  }

  private static List<Map<String, Object>> computeRecentMembers(List<MemberView> members, int limit) {
    List<MemberView> sorted = new ArrayList<>(members);
    sorted.sort((a, b) -> {
      if (a.createdAt() == null && b.createdAt() == null) return 0;
      if (a.createdAt() == null) return 1;
      if (b.createdAt() == null) return -1;
      return b.createdAt().compareTo(a.createdAt());
    });
    List<Map<String, Object>> list = new ArrayList<>();
    for (int i = 0; i < Math.min(limit, sorted.size()); i++) {
      MemberView m = sorted.get(i);
      list.add(Map.of(
          "id", m.id() != null ? m.id() : 0L,
          "name", m.name() != null ? m.name() : "Member #" + m.id(),
          "email", m.email() != null ? m.email() : "—",
          "status", m.status() != null ? m.status() : "ACTIVE",
          "createdAt", m.createdAt() != null ? m.createdAt().toString() : "—"));
    }
    return list;
  }

  private static long countStatus(List<SubscriptionView> rows, String status) {
    return rows.stream().filter(row -> status.equalsIgnoreCase(row.status())).count();
  }

  private static boolean inRange(LocalDate day, LocalDate from, LocalDate to) {
    if (day == null) return from == null && to == null;
    if (from != null && day.isBefore(from)) return false;
    if (to != null && day.isAfter(to)) return false;
    return true;
  }
}
