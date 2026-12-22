package com.paylink;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SchemaMigrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest
    @ValueSource(strings = {
            "accounts", "wallets", "ledger_entries", "holds", "top_ups",
            "billers", "biller_services", "biller_required_fields",
            "payments", "payment_status_history", "idempotency_records",
            "refund_requests", "biller_callbacks", "requery_attempts",
            "fee_rules", "promotions", "commissions", "limit_rules",
            "notifications", "settlement_files", "settlement_records",
            "reconciliation_reports", "reconciliation_differences",
            "audit_logs"})
    void tableExistsAfterMigration(String table) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE LOWER(table_schema) = 'public' "
                        + "AND LOWER(table_name) = ?",
                Integer.class, table);

        assertThat(count).isEqualTo(1);
    }
}
