package com.paylink.payments;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Database idempotency store. The unique (account, key) constraint makes reserve atomic. */
public class JdbcIdempotencyStore implements IdempotencyStore {

  private final JdbcTemplate jdbc;

  public JdbcIdempotencyStore(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<IdempotencyRecord> find(UUID accountId, String key) {
    return jdbc.query(
        "SELECT request_hash, stored_response, expires_at FROM idempotency_records"
            + " WHERE account_id = ? AND idempotency_key = ?",
        (rs, row) -> new IdempotencyRecord(accountId, key, rs.getString(1), rs.getString(2),
            rs.getTimestamp(3).toLocalDateTime().toInstant(ZoneOffset.UTC)),
        accountId, key).stream().findFirst();
  }

  @Override
  public boolean reserve(IdempotencyRecord record, Instant now) {
    int rows = jdbc.update(
        "INSERT INTO idempotency_records (id, account_id, idempotency_key, request_hash,"
            + " stored_response, expires_at) VALUES (?, ?, ?, ?, NULL, ?)"
            + " ON CONFLICT (account_id, idempotency_key) DO UPDATE SET"
            + " request_hash = EXCLUDED.request_hash, stored_response = NULL,"
            + " expires_at = EXCLUDED.expires_at"
            + " WHERE idempotency_records.expires_at <= ?",
        UUID.randomUUID(), record.accountId(), record.key(), record.requestHash(),
        utc(record.expiresAt()), utc(now));
    return rows == 1;
  }

  @Override
  public void complete(UUID accountId, String key, String response) {
    jdbc.update("UPDATE idempotency_records SET stored_response = ?"
        + " WHERE account_id = ? AND idempotency_key = ?", response, accountId, key);
  }

  @Override
  public void release(UUID accountId, String key) {
    jdbc.update("DELETE FROM idempotency_records WHERE account_id = ? AND idempotency_key = ?",
        accountId, key);
  }

  private static Timestamp utc(Instant instant) {
    return Timestamp.valueOf(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
  }
}
