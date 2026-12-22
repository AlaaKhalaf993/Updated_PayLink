package com.paylink.shared;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Append-only record of a money movement or an admin action (FR-25, D-17).
 * Maps the {@code audit_logs} table of V1__init.sql. No setters and {@link Immutable}:
 * rows are inserted once and never changed.
 */
@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "actor_account_id", nullable = false, updatable = false)
    private UUID actorAccountId;

    @Column(name = "ledger_entry_id", updatable = false)
    private UUID ledgerEntryId;

    @Column(nullable = false, updatable = false, length = 100)
    private String action;

    @Column(name = "entity_type", nullable = false, updatable = false, length = 50)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private UUID entityId;

    @Column(nullable = false, updatable = false, length = 1000)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Required by JPA. */
    protected AuditLog() {
    }

    /**
     * Creates a new audit record.
     *
     * @param actorAccountId account that performed the action
     * @param action what happened (e.g. LEDGER_DEBIT, CATALOG_BILLER_CREATED)
     * @param entityType kind of affected object (LEDGER_ENTRY, BILLER, ...)
     * @param entityId id of the affected object
     * @param ledgerEntryId ledger entry id when this is a money movement, else null
     * @param reason why it happened
     * @param createdAt when it happened
     */
    public AuditLog(UUID actorAccountId, String action, String entityType, UUID entityId,
                    UUID ledgerEntryId, String reason, LocalDateTime createdAt) {
        this.actorAccountId = actorAccountId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.ledgerEntryId = ledgerEntryId;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActorAccountId() {
        return actorAccountId;
    }

    public UUID getLedgerEntryId() {
        return ledgerEntryId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
