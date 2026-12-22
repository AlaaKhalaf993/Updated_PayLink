package com.paylink;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SeedDataMigrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void fourBillersExistWithTheirCodes() {
        List<String> codes = jdbc.queryForList(
                "SELECT code FROM billers ORDER BY code", String.class);

        assertThat(codes).containsExactly("AQUACO", "ELECTROCO", "NETCO", "TOPUPNET");
    }

    @Test
    void everyServiceHasACodeAndTheFiveToTenThousandLimits() {
        List<BigDecimal> mins = jdbc.queryForList(
                "SELECT DISTINCT min_amount FROM biller_services", BigDecimal.class);
        List<BigDecimal> maxes = jdbc.queryForList(
                "SELECT DISTINCT max_amount FROM biller_services", BigDecimal.class);
        Integer services = jdbc.queryForObject(
                "SELECT COUNT(*) FROM biller_services WHERE code IS NOT NULL",
                Integer.class);

        assertThat(services).isEqualTo(4);
        assertThat(mins).hasSize(1);
        assertThat(mins.get(0)).isEqualByComparingTo("5.00");
        assertThat(maxes).hasSize(1);
        assertThat(maxes.get(0)).isEqualByComparingTo("10000.00");
    }

    @Test
    void exactlyOneSystemWalletWithoutAccountExists() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM wallets "
                        + "WHERE wallet_type = 'SYSTEM' AND account_id IS NULL",
                Integer.class);

        assertThat(count).isEqualTo(1);
    }
}