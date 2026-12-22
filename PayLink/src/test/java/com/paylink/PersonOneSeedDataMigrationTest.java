package com.paylink;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * V5: fee rules, limits and single-payment bounds from Student Brief section
 * 2.6.
 */
@SpringBootTest
class PersonOneSeedDataMigrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void feeRulesMatchTheBriefForEveryBiller() {
        List<String> rules = jdbc.queryForList(
                "SELECT b.code || ':' || r.fee_type FROM fee_rules r "
                        + "JOIN billers b ON b.id = r.biller_id WHERE r.is_active = TRUE "
                        + "ORDER BY b.code",
                String.class);

        assertThat(rules).containsExactly("AQUACO:FIXED", "ELECTROCO:FIXED",
                "NETCO:TIERED", "TOPUPNET:PERCENTAGE");
    }

    @Test
    void dailyAndVelocityLimitsMatchTheBrief() {
        assertThat(limit("DAILY_BASIC")).isEqualByComparingTo("5000");
        assertThat(limit("DAILY_VERIFIED")).isEqualByComparingTo("30000");
        assertThat(limit("VELOCITY_COUNT")).isEqualByComparingTo("5");
        assertThat(limit("VELOCITY_WINDOW_SECONDS")).isEqualByComparingTo("60");
        assertThat(limit("VELOCITY_BLOCK_MINUTES")).isEqualByComparingTo("10");
    }

    @Test
    void singlePaymentBoundsAreFiveAndTenThousandPounds() {
        BigDecimal min = jdbc.queryForObject(
                "SELECT value FROM fraud_configuration WHERE config_key = 'SINGLE_PAYMENT_MIN'",
                BigDecimal.class);
        BigDecimal max = jdbc.queryForObject(
                "SELECT value FROM fraud_configuration WHERE config_key = 'SINGLE_PAYMENT_MAX'",
                BigDecimal.class);

        assertThat(min).isEqualByComparingTo("5.00");
        assertThat(max).isEqualByComparingTo("10000.00");
    }

    @Test
    void aSecondHoldRowForTheSamePaymentIsImpossible() {
        Integer indexes = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.indexes "
                        + "WHERE LOWER(index_name) = 'uq_holds_payment_id'",
                Integer.class);

        assertThat(indexes).isGreaterThan(0);
    }

    private BigDecimal limit(String name) {
        return jdbc.queryForObject("SELECT value FROM limit_rules WHERE rule_name = ?",
                BigDecimal.class, name);
    }
}
