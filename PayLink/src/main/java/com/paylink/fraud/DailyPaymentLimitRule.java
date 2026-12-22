package com.paylink.fraud;

import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(3)
public class DailyPaymentLimitRule implements FraudRule {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final BigDecimal fallbackBasic;
    private final BigDecimal fallbackVerified;

    public DailyPaymentLimitRule(JdbcTemplate jdbc, Clock clock,
            @Value("${paylink.fraud.daily-basic:5000.00}") BigDecimal basic,
            @Value("${paylink.fraud.daily-verified:30000.00}") BigDecimal verified) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.fallbackBasic = basic;
        this.fallbackVerified = verified;
    }

    @Override
    public Optional<String> check(UUID accountId, Money amount) {
        List<String> levels = jdbc.query(
                "SELECT verification_level FROM accounts WHERE id = ?",
                (rs, row) -> rs.getString(1), accountId);
        if (levels.isEmpty()) {
            return Optional.of("Account does not exist");
        }
        boolean verified = "VERIFIED".equals(levels.get(0));
        String ruleName = verified ? "DAILY_VERIFIED" : "DAILY_BASIC";
        BigDecimal fallback = verified ? fallbackVerified : fallbackBasic;
        BigDecimal limit = configuredLimit(ruleName, fallback);
        LocalDate today = LocalDate.now(clock);
        // PaymentService persists the current request as INITIATED before invoking fraud checks.
        // Count it here, together with competing in-flight payments, instead of adding it twice.
        BigDecimal spent = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customer_account_id = ? "
                        + "AND created_at >= ? AND status IN "
                        + "('INITIATED', 'FUNDS_HELD', 'SENT_TO_BILLER', 'COMPLETED', 'UNKNOWN')",
                BigDecimal.class, accountId, today.atStartOfDay());
        BigDecimal total = spent == null ? BigDecimal.ZERO : spent;
        return total.compareTo(limit) > 0
                ? Optional.of("Daily " + (verified ? "verified" : "basic")
                        + " limit of " + limit.toPlainString() + " EGP exceeded")
                : Optional.empty();
    }

    private BigDecimal configuredLimit(String name, BigDecimal fallback) {
        List<BigDecimal> rows = jdbc.query("SELECT value FROM limit_rules WHERE rule_name = ?",
                (rs, row) -> rs.getBigDecimal(1), name);
        return rows.isEmpty() ? fallback : rows.get(0);
    }
}
