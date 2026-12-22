package com.paylink.reconciliation;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettlementRecordRepository extends JpaRepository<SettlementRecord, UUID> {

List<SettlementRecord> findBySettlementFileId(UUID settlementFileId);
}