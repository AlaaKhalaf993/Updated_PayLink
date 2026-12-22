package com.paylink.shared;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single entry point for writing audit records. Joins the caller's transaction so the
 * audit row and the business change commit or roll back together.
 */
@Service
public class AuditLogService {

    /** entity_type used for money movements. */
    public static final String LEDGER_ENTRY = "LEDGER_ENTRY";

    private final AuditLogRepository repository;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param repository append-only audit repository
     * @param clock source of time (injectable for tests)
     */
    public AuditLogService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Appends an audit record for an admin action on any entity.
     *
     * @param actor account that performed the action
     * @param action what was done
     * @param entityType kind of the affected object
     * @param entityId id of the affected object
     * @param reason why
     * @return the stored record
     */
    @Transactional
    public AuditLog record(UUID actor, String action, String entityType, UUID entityId,
                           String reason) {
        return save(actor, action, entityType, entityId, null, reason);
    }

    /**
     * Appends an audit record for a money movement (FR-25): the ledger entry id is stored
     * both as the affected entity and in the ledger_entry_id column.
     *
     * @param actor account (or system account) that caused the movement
     * @param action what was done, e.g. LEDGER_HOLD
     * @param ledgerEntryId the ledger entry just inserted
     * @param reason why
     * @return the stored record
     */
    @Transactional
    public AuditLog recordLedgerEntry(UUID actor, String action, UUID ledgerEntryId,
                                      String reason) {
        return save(actor, action, LEDGER_ENTRY, ledgerEntryId, ledgerEntryId, reason);
    }

    private AuditLog save(UUID actor, String action, String entityType, UUID entityId,
                          UUID ledgerEntryId, String reason) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(reason, "reason");
        return repository.save(new AuditLog(actor, action, entityType, entityId,
                ledgerEntryId, reason, LocalDateTime.now(clock)));
    }

    /** Audit trail of one object, oldest first. */
    @Transactional(readOnly = true)
    public Page<AuditLog> historyOf(String entityType, UUID entityId, Pageable pageable) {
        return repository.findByEntityTypeAndEntityIdOrderByCreatedAtAsc(
                entityType, entityId, pageable);
    }

    /** Latest audit records, newest first. */
    @Transactional(readOnly = true)
    public Page<AuditLog> latest(Pageable pageable) {
        return repository.findAllByOrderByCreatedAtDesc(pageable);
    }
}
