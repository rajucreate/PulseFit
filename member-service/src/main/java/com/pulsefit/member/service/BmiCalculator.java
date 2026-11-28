package com.pulsefit.member.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class BmiCalculator {
  private BmiCalculator() {}

  public static BigDecimal calculate(BigDecimal weightKg, BigDecimal heightCm) {
    if (weightKg == null || heightCm == null || heightCm.signum() <= 0) {
      return null;
    }
    BigDecimal heightM = heightCm.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
    return weightKg.divide(heightM.multiply(heightM), 1, RoundingMode.HALF_UP);
  }
}
