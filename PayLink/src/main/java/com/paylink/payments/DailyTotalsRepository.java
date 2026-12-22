package com.paylink.payments;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DailyTotalsRepository {

  private final JdbcTemplate jdbc;

  public DailyTotalsRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  PaymentTotals paymentTotals(LocalDate day) {
    return jdbc.queryForObject(
        "SELECT COUNT(*), COALESCE(SUM(amount), 0), "
            + "COALESCE(SUM(CASE WHEN status = 'COMPLETED' THEN fee_amount ELSE 0 END), 0) "
            + "FROM payments WHERE created_at >= ? AND created_at < ?",
        (rs, rowNum) -> new PaymentTotals(rs.getInt(1), rs.getBigDecimal(2), rs.getBigDecimal(3)),
        day.atStartOfDay(), day.plusDays(1).atStartOfDay());
  }

  BigDecimal commissionsPaid(LocalDate day) {
    BigDecimal total = jdbc.queryForObject(
        "SELECT COALESCE(SUM(c.amount), 0) FROM commissions c "
            + "JOIN payments p ON p.id = c.payment_id "
            + "WHERE p.created_at >= ? AND p.created_at < ?",
        BigDecimal.class, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    return total == null ? BigDecimal.ZERO : total;
  }

  Map<String, Integer> failuresPerBiller(LocalDate day) {
    List<Map.Entry<String, Integer>> rows = jdbc.query(
        "SELECT b.code, COUNT(*) FROM payments p "
            + "JOIN biller_services bs ON bs.id = p.biller_service_id "
            + "JOIN billers b ON b.id = bs.biller_id "
            + "WHERE p.status = 'FAILED' AND p.created_at >= ? AND p.created_at < ? "
            + "GROUP BY b.code ORDER BY b.code",
        (rs, rowNum) -> Map.entry(rs.getString(1), rs.getInt(2)),
        day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    Map<String, Integer> failures = new LinkedHashMap<>();
    rows.forEach(entry -> failures.put(entry.getKey(), entry.getValue()));
    return failures;
  }

  String roleOf(UUID accountId) {
    List<String> roles = jdbc.queryForList(
        "SELECT role FROM accounts WHERE id = ?", String.class, accountId);
    return roles.isEmpty() ? null : roles.get(0);
  }

  record PaymentTotals(int count, BigDecimal amount, BigDecimal feesEarned) {
  }
}
