package com.paylink.payments.adapter;

import com.paylink.payments.FraudPort;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Runs the fraud rules in order. The first rule that refuses stops the chain. */
public class ChainFraudPort implements FraudPort {

    /** One link of the chain. */
    public interface FraudRule {
        Optional<String> check(UUID accountId, Money amount);
    }

    private final List<FraudRule> rules;

    public ChainFraudPort(List<FraudRule> rules) {
        this.rules = rules;
    }

    @Override
    public Optional<String> rejectionReason(UUID accountId, Money amount) {
        for (FraudRule rule : rules) {
            Optional<String> reason = rule.check(accountId, amount);
            if (reason.isPresent()) {
                return reason;
            }
        }
        return Optional.empty();
    }

    /** Refuses a blocked account. */
    public static class BlockedAccountRule implements FraudRule {

        private final JdbcTemplate jdbc;

        public BlockedAccountRule(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @Override
        public Optional<String> check(UUID accountId, Money amount) {
            Integer blocked = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM accounts WHERE id = ? AND is_blocked = TRUE"
                            + " AND (blocked_until IS NULL OR blocked_until > CURRENT_TIMESTAMP)",
                    Integer.class, accountId);
            return blocked != null && blocked > 0
                    ? Optional.of("Account is blocked") : Optional.empty();
        }
    }

    /** Refuses a payment that takes the day's total over the account's daily limit. */
    public static class DailyLimitRule implements FraudRule {

        private final JdbcTemplate jdbc;
        private final BigDecimal basicDefault;
        private final BigDecimal verifiedDefault;

        public DailyLimitRule(JdbcTemplate jdbc, BigDecimal basicDefault,
                              BigDecimal verifiedDefault) {
            this.jdbc = jdbc;
            this.basicDefault = basicDefault;
            this.verifiedDefault = verifiedDefault;
        }

        static boolean exceeds(BigDecimal spentToday, BigDecimal amount, BigDecimal limit) {
            return spentToday.add(amount).compareTo(limit) > 0;
        }

        @Override
        public Optional<String> check(UUID accountId, Money amount) {
            boolean verified = "VERIFIED".equals(jdbc.queryForObject(
                    "SELECT verification_level FROM accounts WHERE id = ?", String.class, accountId));
            String ruleName = verified ? "DAILY_VERIFIED" : "DAILY_BASIC";
            BigDecimal limit = jdbc.query("SELECT value FROM limit_rules WHERE rule_name = ?",
                            (rs, row) -> rs.getBigDecimal(1), ruleName).stream().findFirst()
                    .orElse(verified ? verifiedDefault : basicDefault);
            // The payment being checked is still INITIATED, so it is not counted here.
            BigDecimal spent = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE customer_account_id = ?"
                            + " AND created_at >= CURRENT_DATE"
                            + " AND status IN ('FUNDS_HELD', 'SENT_TO_BILLER', 'COMPLETED', 'UNKNOWN')",
                    BigDecimal.class, accountId);
            return exceeds(spent, amount.amount(), limit)
                    ? Optional.of("Daily limit of " + limit.toPlainString() + " exceeded")
                    : Optional.empty();
        }
    }
}