package com.paylink.fraud;

import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public class SinglePaymentLimitRule implements FraudRule {
    private final JdbcTemplate jdbc;
    private final BigDecimal fallbackMinimum;
    private final BigDecimal fallbackMaximum;

    public SinglePaymentLimitRule(JdbcTemplate jdbc,
            @Value("${paylink.fraud.single-min:5.00}") BigDecimal minimum,
            @Value("${paylink.fraud.single-max:10000.00}") BigDecimal maximum) {
        this.jdbc = jdbc;
        this.fallbackMinimum = minimum;
        this.fallbackMaximum = maximum;
    }

    @Override
    public Optional<String> check(UUID accountId, Money amount) {
        BigDecimal minimum = configuredValue("SINGLE_PAYMENT_MIN", fallbackMinimum);
        BigDecimal maximum = configuredValue("SINGLE_PAYMENT_MAX", fallbackMaximum);
        if (amount.amount().compareTo(minimum) < 0) {
            return Optional.of("Minimum payment is " + minimum.toPlainString() + " EGP");
        }
        if (amount.amount().compareTo(maximum) > 0) {
            return Optional.of("Maximum single payment is " + maximum.toPlainString() + " EGP");
        }
        return Optional.empty();
    }

    private BigDecimal configuredValue(String key, BigDecimal fallback) {
        List<BigDecimal> values = jdbc.query(
                "SELECT value FROM fraud_configuration WHERE config_key = ?",
                (rs, row) -> rs.getBigDecimal(1), key);
        return values.isEmpty() ? fallback : values.get(0);
    }
}
