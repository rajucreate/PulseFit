package com.pulsefit.member.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(
    name = "members",
    uniqueConstraints = @UniqueConstraint(name = "uk_member_email", columnNames = "email"))
public class Member {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String name;

  @Column(unique = true)
  private String email;

  @Column(nullable = false)
  private String contact;

  private LocalDate dateOfBirth;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private MemberStatus status;

  private String gender;

  @Column(name = "height_cm", precision = 5, scale = 1)
  private BigDecimal heightCm;

  @Column(name = "weight_kg", precision = 5, scale = 1)
  private BigDecimal weightKg;

  @Column(precision = 4, scale = 1)
  private BigDecimal bmi;

  @Column(nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  protected Member() {}

  public Member(
      String name, String email, String contact, LocalDate dateOfBirth, MemberStatus status) {
    this.name = name;
    this.email = email;
    this.contact = contact;
    this.dateOfBirth = dateOfBirth;
    this.status = status;
  }

  @PrePersist
  void onCreate() {
    createdAt = OffsetDateTime.now();
    if (status == null) status = MemberStatus.ACTIVE;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getEmail() {
    return email;
  }

  public String getContact() {
    return contact;
  }

  public LocalDate getDateOfBirth() {
    return dateOfBirth;
  }

  public MemberStatus getStatus() {
    return status;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public String getGender() {
    return gender;
  }

  public BigDecimal getHeightCm() {
    return heightCm;
  }

  public BigDecimal getWeightKg() {
    return weightKg;
  }

  public BigDecimal getBmi() {
    return bmi;
  }

  public void update(
      String name, String email, String contact, LocalDate dateOfBirth, MemberStatus status) {
    this.name = name;
    this.email = email;
    this.contact = contact;
    this.dateOfBirth = dateOfBirth;
    this.status = status;
  }

  public void applyBodyMetrics(String gender, BigDecimal heightCm, BigDecimal weightKg, BigDecimal bmi) {
    this.gender = gender;
    this.heightCm = heightCm;
    this.weightKg = weightKg;
    this.bmi = bmi;
  }
}
