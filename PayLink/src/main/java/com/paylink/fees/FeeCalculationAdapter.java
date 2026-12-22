package com.paylink.fees;

import com.paylink.payments.FeePort;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Fee module adapter for the payments module. Rules are read from the Catalog-owned schema. */
@Component
public class FeeCalculationAdapter implements FeePort {
    private record ServiceFeeContext(UUID billerId, String billerCode, String category) { }
    private record FeeRule(String type, BigDecimal fixed, BigDecimal percentage, BigDecimal minimum,
            BigDecimal threshold, BigDecimal below, BigDecimal above) { }

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public FeeCalculationAdapter(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public Money feeFor(ServiceId serviceId, Money amount) {
        if (amount == null || amount.amount().signum() < 0) {
            throw new IllegalArgumentException("Payment amount must be non-negative");
        }
        ServiceFeeContext context = jdbc.query(
                "SELECT b.id, b.code, b.category FROM biller_services s "
                        + "JOIN billers b ON b.id = s.biller_id "
                        + "WHERE s.code = ? AND s.is_active = TRUE"
                        + " AND b.is_active = TRUE",
                (rs, row) -> new ServiceFeeContext(rs.getObject(1, UUID.class),
                        rs.getString(2), rs.getString(3)), serviceId.value())
                .stream().findFirst().orElseThrow(() ->
                        new IllegalArgumentException(
                                "Unknown or inactive service: " + serviceId.value()));

        LocalDateTime now = LocalDateTime.now(clock);
        List<BigDecimal> promotionFees = jdbc.query(
                "SELECT fee_override FROM promotions WHERE biller_id = ? "
                        + "AND start_date <= ? AND end_date >= ? ORDER BY start_date DESC",
                (rs, row) -> rs.getBigDecimal(1), context.billerId(), now, now);
        if (!promotionFees.isEmpty()) {
            return new Money(promotionFees.get(0).setScale(2, RoundingMode.UNNECESSARY));
        }

        List<FeeRule> rules = jdbc.query(
                "SELECT fee_type, fixed_amount, percentage, min_fee, tier_threshold, "
                        + "fee_below_threshold, fee_above_threshold FROM fee_rules "
                        + "WHERE biller_id = ? AND is_active = TRUE ORDER BY updated_at DESC",
                (rs, row) -> new FeeRule(rs.getString(1), rs.getBigDecimal(2), rs.getBigDecimal(3),
                        rs.getBigDecimal(4), rs.getBigDecimal(5),
                        rs.getBigDecimal(6), rs.getBigDecimal(7)),
                context.billerId());
        FeeRule rule = rules.isEmpty() ? defaultRule(context.category()) : rules.get(0);
        return new Money(strategy(rule).calculate(amount.amount()));
    }

    private static FeeRule defaultRule(String category) {
        return switch (category) {
            case "ELECTRICITY", "WATER" -> new FeeRule("FIXED", new BigDecimal("2.50"),
                    null, null, null, null, null);
            case "MOBILE" -> new FeeRule("PERCENTAGE", null, new BigDecimal("1.5"),
                    new BigDecimal("1.00"), null, null, null);
            case "INTERNET" -> new FeeRule("TIERED", null, null, null,
                    new BigDecimal("200.00"), new BigDecimal("2.00"), new BigDecimal("4.00"));
            default -> throw new IllegalArgumentException(
                    "No fee strategy for category " + category);
        };
    }

    private static FeeStrategy strategy(FeeRule rule) {
        return switch (rule.type()) {
            case "FIXED" -> new FixedFeeStrategy(rule.fixed());
            case "PERCENTAGE" -> new PercentageFeeStrategy(rule.percentage(), rule.minimum());
            case "TIERED" -> new TieredFeeStrategy(rule.threshold(), rule.below(), rule.above());
            default -> throw new IllegalArgumentException(
                    "Unsupported fee rule type " + rule.type());
        };
    }
}
