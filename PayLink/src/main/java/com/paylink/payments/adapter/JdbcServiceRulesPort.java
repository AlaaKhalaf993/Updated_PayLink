package com.paylink.payments.adapter;

import com.paylink.payments.ServiceRulesPort;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;

/** Checks that the service is active and the amount is inside its limits. */
public class JdbcServiceRulesPort implements ServiceRulesPort {

    /** One service with its biller. */
    record Row(BigDecimal min, BigDecimal max, boolean serviceActive, boolean billerActive) {
    }

    private final JdbcTemplate jdbc;

    public JdbcServiceRulesPort(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    static Optional<String> check(Row row, BigDecimal amount) {
        if (!row.serviceActive() || !row.billerActive()) {
            return Optional.of("Service is not available");
        }
        if (amount.compareTo(row.min()) < 0) {
            return Optional.of("Amount is below the minimum " + row.min().toPlainString());
        }
        if (amount.compareTo(row.max()) > 0) {
            return Optional.of("Amount is above the maximum " + row.max().toPlainString());
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> rejectionReason(ServiceId serviceId, Money amount) {
        List<Row> rows = jdbc.query(
                "SELECT s.min_amount, s.max_amount, s.is_active, b.is_active FROM biller_services s"
                        + " JOIN billers b ON b.id = s.biller_id WHERE s.code = ?",
                (rs, row) -> new Row(rs.getBigDecimal(1), rs.getBigDecimal(2), rs.getBoolean(3),
                        rs.getBoolean(4)),
                serviceId.value());
        return rows.isEmpty() ? Optional.of("Unknown service") : check(rows.get(0), amount.amount());
    }
}