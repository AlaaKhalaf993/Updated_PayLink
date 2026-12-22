package com.paylink.payments;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Saves payments and every status change in the V1 tables. */
public class JdbcPaymentRepository implements PaymentRepository {

  private static final String SELECT =
          "SELECT p.id, p.customer_account_id, p.agent_account_id, b.code, s.code, "
                  + "p.biller_account_ref,"
                  + " p.idempotency_key, p.reference, p.amount, p.fee_amount, p.status, p.failure_reason"
                  + " FROM payments p JOIN biller_services s ON s.id = p.biller_service_id"
                  + " JOIN billers b ON b.id = s.biller_id";

  private final JdbcTemplate jdbc;

  public JdbcPaymentRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public void save(Payment p) {
    String previous = jdbc.queryForList("SELECT status FROM payments WHERE id = ?",
            String.class, p.id()).stream().findFirst().orElse(null);
    if (previous == null) {
      insert(p);
    } else {
      jdbc.update("UPDATE payments SET fee_amount = ?, total_amount = ?, status = ?,"
                      + " failure_reason = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
              p.fee().amount(), p.amount().add(p.fee()).amount(), p.status().name(),
              p.failureReason(), p.id());
    }
    if (!p.status().name().equals(previous)) {
      jdbc.update("INSERT INTO payment_status_history (id, payment_id, from_status, to_status,"
                      + " note) VALUES (?, ?, ?, ?, ?)",
              UUID.randomUUID(), p.id(), previous, p.status().name(), p.failureReason());
    }
  }

  private void insert(Payment p) {
    // An unknown wallet or service gives NULL, which the NOT NULL columns refuse.
    jdbc.update("INSERT INTO payments (id, reference, customer_account_id, "
                    + "agent_account_id, wallet_id,"
                    + " biller_service_id, biller_account_ref, idempotency_key, amount, fee_amount,"
                    + " total_amount, status, failure_reason) VALUES (?, ?, ?, ?,"
                    + " (SELECT id FROM wallets WHERE account_id = ?),"
                    + " (SELECT s.id FROM biller_services s JOIN billers b ON b.id = s.biller_id"
                    + " WHERE b.code = ? AND s.code = ?), ?, ?, ?, ?, ?, ?, ?)",
            p.id(), p.reference().value(), p.accountId(), p.agentAccountId(), p.accountId(),
            p.billerId().value(), p.serviceId().value(), p.billerAccountRef(), p.idempotencyKey(),
            p.amount().amount(),
            p.fee().amount(), p.amount().add(p.fee()).amount(), p.status().name(),
            p.failureReason());
  }

  @Override
  public Optional<Payment> findById(UUID id) {
    return jdbc.query(SELECT + " WHERE p.id = ?", (rs, row) -> map(rs), id)
            .stream().findFirst();
  }

  @Override
  public Optional<Payment> findByReference(Reference reference) {
    return jdbc.query(SELECT + " WHERE p.reference = ?", (rs, row) -> map(rs), reference.value())
            .stream().findFirst();
  }

  /** The payments a biller never answered (FR-13). */
  public List<Payment> findByStatus(PaymentStatus status) {
    return jdbc.query(SELECT + " WHERE p.status = ?", (rs, row) -> map(rs), status.name());
  }

  /** When the payment last became UNKNOWN (FR-13). */
  public Optional<Instant> unknownSince(UUID paymentId) {
    List<Timestamp> rows = jdbc.queryForList("SELECT MAX(changed_at) FROM payment_status_history"
            + " WHERE payment_id = ? AND to_status = ?", Timestamp.class, paymentId, "UNKNOWN");
    return rows.isEmpty() || rows.get(0) == null
            ? Optional.empty()
            : Optional.of(rows.get(0).toInstant());
  }

  /** The status changes of one payment, oldest first (FR-20). */
  public List<String> history(UUID paymentId) {
    return jdbc.queryForList("SELECT to_status FROM payment_status_history"
            + " WHERE payment_id = ? ORDER BY changed_at", String.class, paymentId);
  }

  private static Payment map(ResultSet rs) throws SQLException {
    return new Payment((UUID) rs.getObject(1), (UUID) rs.getObject(2),
            new BillerId(rs.getString(4)), new ServiceId(rs.getString(5)), rs.getString(6),
            rs.getString(7), new Reference(rs.getString(8)), new Money(rs.getBigDecimal(9)),
            new Money(rs.getBigDecimal(10)), PaymentStatus.valueOf(rs.getString(11)),
            rs.getString(12), (UUID) rs.getObject(3));
  }
}
