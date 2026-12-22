package com.paylink.payments.adapter;

import com.paylink.payments.FeePort;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/** Fee from the active rule of the biller (fee_rules), or a default when there is none. */
public class JdbcFeePort implements FeePort {

    /** One row of fee_rules. */
    record Rule(String type, BigDecimal fixed, BigDecimal percentage, BigDecimal minFee,
                BigDecimal threshold, BigDecimal below, BigDecimal above) {

        BigDecimal feeFor(BigDecimal amount) {
            BigDecimal fee = switch (type) {
                case "FIXED" -> orZero(fixed);
                case "PERCENTAGE" -> {
                    BigDecimal percent = orZero(percentage).multiply(amount)
                            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                    yield percent.max(orZero(minFee));
                }
                case "TIERED" -> amount.compareTo(orZero(threshold)) <= 0 ? orZero(below) : orZero(above);
                default -> BigDecimal.ZERO;
            };
            return fee.setScale(2, RoundingMode.HALF_UP);
        }

        private static BigDecimal orZero(BigDecimal value) {
            return value == null ? BigDecimal.ZERO : value;
        }
    }

    private final JdbcTemplate jdbc;
    private final BigDecimal defaultFee;

    public JdbcFeePort(JdbcTemplate jdbc, BigDecimal defaultFee) {
        this.jdbc = jdbc;
        this.defaultFee = defaultFee;
    }

    @Override
    public Money feeFor(ServiceId serviceId, Money amount) {
        List<Rule> rules = jdbc.query(
                "SELECT r.fee_type, r.fixed_amount, r.percentage, r.min_fee, r.tier_threshold,"
                        + " r.fee_below_threshold, r.fee_above_threshold FROM fee_rules r"
                        + " JOIN biller_services s ON s.biller_id = r.biller_id"
                        + " WHERE s.code = ? AND r.is_active = TRUE",
                (rs, row) -> new Rule(rs.getString(1), rs.getBigDecimal(2), rs.getBigDecimal(3),
                        rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getBigDecimal(7)),
                serviceId.value());
        BigDecimal fee = rules.isEmpty()
                ? defaultFee.setScale(2, RoundingMode.HALF_UP)
                : rules.get(0).feeFor(amount.amount());
        return new Money(fee);
    }
}