package com.paylink.payments.adapter;

import com.paylink.payments.FraudPort;
import com.paylink.payments.ServiceRulesPort;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Database-backed fraud and service-rules ports. The wallet port and the fee port are no longer
 * here: the accounts module provides AccountsWalletPortAdapter and the fees module provides
 * FeeCalculationAdapter, so a fallback would give two beans of the same type.
 */
@Configuration
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class DemoPortsConfig {

    @Bean
    @ConditionalOnMissingBean(FraudPort.class)
    public FraudPort fraudPort(JdbcTemplate jdbc,
                               @Value("${paylink.fraud.daily-basic:5000}") BigDecimal basic,
                               @Value("${paylink.fraud.daily-verified:20000}") BigDecimal verified) {
        return new ChainFraudPort(List.of(
                new ChainFraudPort.BlockedAccountRule(jdbc),
                new ChainFraudPort.DailyLimitRule(jdbc, basic, verified)));
    }

    @Bean
    @ConditionalOnMissingBean(ServiceRulesPort.class)
    public ServiceRulesPort serviceRulesPort(JdbcTemplate jdbc) {
        return new JdbcServiceRulesPort(jdbc);
    }
}
