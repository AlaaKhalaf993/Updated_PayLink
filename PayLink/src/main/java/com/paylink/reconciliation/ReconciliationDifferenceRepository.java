package com.paylink.reconciliation;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationDifferenceRepository
extends JpaRepository<ReconciliationDifference, UUID> {

List<ReconciliationDifference> findByReconciliationReportId(UUID reconciliationReportId);
}