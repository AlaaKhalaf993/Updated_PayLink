package com.paylink.payments.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ServiceRulesTest {

    private static final JdbcServiceRulesPort.Row ACTIVE =
            new JdbcServiceRulesPort.Row(new BigDecimal("5.00"), new BigDecimal("10000.00"), true, true);

    @Test
    void amountInsideTheLimitsIsAllowed() {
        assertThat(JdbcServiceRulesPort.check(ACTIVE, new BigDecimal("5.00"))).isEmpty();
        assertThat(JdbcServiceRulesPort.check(ACTIVE, new BigDecimal("10000.00"))).isEmpty();
    }

    @Test
    void amountOutsideTheLimitsIsRefused() {
        assertThat(JdbcServiceRulesPort.check(ACTIVE, new BigDecimal("4.99"))).isPresent();
        assertThat(JdbcServiceRulesPort.check(ACTIVE, new BigDecimal("10000.01"))).isPresent();
    }

    @Test
    void inactiveServiceOrBillerIsRefused() {
        var inactiveService = new JdbcServiceRulesPort.Row(BigDecimal.ONE, BigDecimal.TEN, false, true);
        var inactiveBiller = new JdbcServiceRulesPort.Row(BigDecimal.ONE, BigDecimal.TEN, true, false);
        assertThat(JdbcServiceRulesPort.check(inactiveService, BigDecimal.TEN)).isPresent();
        assertThat(JdbcServiceRulesPort.check(inactiveBiller, BigDecimal.TEN)).isPresent();
    }
}