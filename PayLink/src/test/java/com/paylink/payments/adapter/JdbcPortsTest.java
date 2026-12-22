package com.paylink.payments.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JdbcPortsTest {

  @Test
  void fixedFeeIsTheFlatAmount() {
    JdbcFeePort.Rule rule = rule("FIXED", "5.00", null, null, null, null, null);

    assertEquals(new BigDecimal("5.00"), rule.feeFor(new BigDecimal("100.00")));
  }

  @Test
  void percentageFeeIsAppliedAndRounded() {
    JdbcFeePort.Rule rule = rule("PERCENTAGE", null, "1.5", null, null, null, null);

    assertEquals(new BigDecimal("1.50"), rule.feeFor(new BigDecimal("100.00")));
    assertEquals(new BigDecimal("0.02"), rule.feeFor(new BigDecimal("1.00")));
  }

  @Test
  void percentageFeeNeverGoesBelowTheMinimum() {
    JdbcFeePort.Rule rule = rule("PERCENTAGE", null, "1.0", "3.00", null, null, null);

    assertEquals(new BigDecimal("3.00"), rule.feeFor(new BigDecimal("100.00")));
  }

  @Test
  void tieredFeeUsesTheSideOfTheThreshold() {
    JdbcFeePort.Rule rule = rule("TIERED", null, null, null, "200.00", "2.00", "6.00");

    assertEquals(new BigDecimal("2.00"), rule.feeFor(new BigDecimal("200.00")));
    assertEquals(new BigDecimal("2.00"), rule.feeFor(new BigDecimal("150.00")));
    assertEquals(new BigDecimal("6.00"), rule.feeFor(new BigDecimal("500.00")));
  }

  @Test
  void anUnknownFeeTypeCostsNothing() {
    JdbcFeePort.Rule rule = rule("SOMETHING_NEW", null, null, null, null, null, null);

    assertEquals(new BigDecimal("0.00"), rule.feeFor(new BigDecimal("100.00")));
  }

  @Test
  void aMissingValueInTheRuleCountsAsZero() {
    JdbcFeePort.Rule rule = rule("FIXED", null, null, null, null, null, null);

    assertEquals(new BigDecimal("0.00"), rule.feeFor(new BigDecimal("100.00")));
  }

  @Test
  void anActiveServiceInsideItsLimitsIsAccepted() {
    assertEquals(Optional.empty(),
        JdbcServiceRulesPort.check(row("10.00", "1000.00", true, true), new BigDecimal("50.00")));
  }

  @Test
  void anInactiveServiceOrBillerIsRejected() {
    assertEquals(Optional.of("Service is not available"),
        JdbcServiceRulesPort.check(row("10.00", "1000.00", false, true), new BigDecimal("50.00")));
    assertEquals(Optional.of("Service is not available"),
        JdbcServiceRulesPort.check(row("10.00", "1000.00", true, false), new BigDecimal("50.00")));
  }

  @Test
  void anAmountBelowTheMinimumIsRejected() {
    assertEquals(Optional.of("Amount is below the minimum 10.00"),
        JdbcServiceRulesPort.check(row("10.00", "1000.00", true, true), new BigDecimal("9.99")));
  }

  @Test
  void anAmountAboveTheMaximumIsRejected() {
    assertEquals(Optional.of("Amount is above the maximum 1000.00"),
        JdbcServiceRulesPort.check(row("10.00", "1000.00", true, true), new BigDecimal("1000.01")));
  }

  @Test
  void theBoundariesThemselvesAreAccepted() {
    assertTrue(JdbcServiceRulesPort
        .check(row("10.00", "1000.00", true, true), new BigDecimal("10.00")).isEmpty());
    assertTrue(JdbcServiceRulesPort
        .check(row("10.00", "1000.00", true, true), new BigDecimal("1000.00")).isEmpty());
  }

  private static JdbcFeePort.Rule rule(String type, String fixed, String percentage, String minFee,
      String threshold, String below, String above) {
    return new JdbcFeePort.Rule(type, decimal(fixed), decimal(percentage), decimal(minFee),
        decimal(threshold), decimal(below), decimal(above));
  }

  private static JdbcServiceRulesPort.Row row(String min, String max, boolean serviceActive,
      boolean billerActive) {
    return new JdbcServiceRulesPort.Row(decimal(min), decimal(max), serviceActive, billerActive);
  }

  private static BigDecimal decimal(String value) {
    return value == null ? null : new BigDecimal(value);
  }
}
