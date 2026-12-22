package com.paylink.shared;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * Append-only repository: extends {@link Repository}, NOT JpaRepository, so there is
 * deliberately no update or delete operation available (D-17).
 */
public interface AuditLogRepository extends Repository<AuditLog, UUID> {

    /** Inserts a new audit row. Only {@link AuditLogService} should call this. */
    AuditLog save(AuditLog auditLog);

    Optional<AuditLog> findById(UUID id);

    Page<AuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtAsc(
            String entityType, UUID entityId, Pageable pageable);

    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
