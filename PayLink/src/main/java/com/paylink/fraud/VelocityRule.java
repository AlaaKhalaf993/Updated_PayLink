package com.paylink.fraud;

import com.paylink.shared.AuditLogService;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(4)
public class VelocityRule implements FraudRule {
    private final JdbcTemplate jdbc;
    private final AuditLogService audit;
    private final Clock clock;
    private final BigDecimal fallbackCount;
    private final BigDecimal fallbackWindowSeconds;
    private final BigDecimal fallbackBlockMinutes;

    public VelocityRule(JdbcTemplate jdbc, AuditLogService audit, Clock clock,
            @Value("${paylink.fraud.velocity-count:5}") BigDecimal count,
            @Value("${paylink.fraud.velocity-window-seconds:60}") BigDecimal windowSeconds,
            @Value("${paylink.fraud.velocity-block-minutes:10}") BigDecimal blockMinutes) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
        this.fallbackCount = count;
        this.fallbackWindowSeconds = windowSeconds;
        this.fallbackBlockMinutes = blockMinutes;
    }

    @Override
    public Optional<String> check(UUID accountId, Money amount) {
        int limit = configured("VELOCITY_COUNT", fallbackCount).intValueExact();
        long windowSeconds = configured("VELOCITY_WINDOW_SECONDS",
                fallbackWindowSeconds).longValueExact();
        long blockMinutes = configured("VELOCITY_BLOCK_MINUTES",
                fallbackBlockMinutes).longValueExact();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime windowStart = now.minusSeconds(windowSeconds);
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payments WHERE customer_account_id = ? AND created_at >= ? "
                        + "AND status IN ('INITIATED', 'FUNDS_HELD', 'SENT_TO_BILLER', "
                        + "'COMPLETED', 'UNKNOWN')",
                Integer.class, accountId, windowStart);
        if (count == null || count <= limit) {
            return Optional.empty();
        }
        String reason = "More than " + limit + " payments within " + windowSeconds
                + " seconds; account blocked for " + blockMinutes + " minutes";
        LocalDateTime until = now.plusMinutes(blockMinutes);
        jdbc.update("UPDATE accounts SET is_blocked = TRUE, blocked_until = ?, "
                + "block_reason = ? WHERE id = ?",
                until, reason, accountId);
        audit.record(accountId, "ACCOUNT_VELOCITY_BLOCKED", "ACCOUNT", accountId, reason);
        return Optional.of(reason);
    }

    private BigDecimal configured(String name, BigDecimal fallback) {
        List<BigDecimal> values = jdbc.query("SELECT value FROM limit_rules WHERE rule_name = ?",
                (rs, row) -> rs.getBigDecimal(1), name);
        return values.isEmpty() ? fallback : values.get(0);
    }
}
