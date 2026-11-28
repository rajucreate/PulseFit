package com.pulsefit.reporting.controller;

import com.pulsefit.reporting.service.ReportService;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports/analytics")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAnalyticsController {
  private final ReportService service;

  public AdminAnalyticsController(ReportService service) {
    this.service = service;
  }

  @GetMapping("/overview")
  public Map<String, Object> overview(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) Long facilityId) {
    return service.analyticsOverview(from, to, facilityId);
  }

  @GetMapping("/revenue")
  public Map<String, Object> revenue(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return service.analyticsRevenue(from, to);
  }

  @GetMapping("/members")
  public Map<String, Object> members(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return service.analyticsMembers(from, to);
  }

  @GetMapping("/subscriptions")
  public Map<String, Object> subscriptions(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return service.analyticsSubscriptions(from, to);
  }

  @GetMapping("/attendance")
  public Map<String, Object> attendance(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) Long facilityId) {
    return service.analyticsAttendance(from, to, facilityId);
  }

  @GetMapping("/trainers")
  public Map<String, Object> trainers(
      @RequestParam(required = false) Long facilityId) {
    return service.analyticsTrainers(facilityId);
  }

  @GetMapping("/facilities")
  public Map<String, Object> facilities(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return service.analyticsFacilities(from, to);
  }
}
