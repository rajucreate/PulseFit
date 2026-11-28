package com.pulsefit.member;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.pulsefit.member.service.BmiCalculator;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class BmiCalculatorTest {
  @Test
  void roundsToOneDecimal() {
    assertEquals(new BigDecimal("22.9"), BmiCalculator.calculate(new BigDecimal("70"), new BigDecimal("175")));
  }

  @Test
  void blankUntilBothValuesExist() {
    assertNull(BmiCalculator.calculate(null, new BigDecimal("175")));
    assertNull(BmiCalculator.calculate(new BigDecimal("70"), null));
  }
}
