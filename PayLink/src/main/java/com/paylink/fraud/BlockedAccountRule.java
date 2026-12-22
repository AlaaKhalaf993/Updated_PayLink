package com.paylink.fraud;

import com.paylink.shared.Money;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class BlockedAccountRule implements FraudRule {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public BlockedAccountRule(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public Optional<String> check(UUID accountId, Money amount) {
        Integer blocked = jdbc.queryForObject(
                "SELECT COUNT(*) FROM accounts WHERE id = ? AND is_blocked = TRUE "
                        + "AND (blocked_until IS NULL OR blocked_until > ?)",
                Integer.class, accountId, LocalDateTime.now(clock));
        return blocked != null && blocked > 0
                ? Optional.of("Account is blocked") : Optional.empty();
    }
}
