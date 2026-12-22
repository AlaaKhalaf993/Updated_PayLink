package com.paylink.reconciliation;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettlementFileRepository extends JpaRepository<SettlementFile, UUID> {

Optional<SettlementFile> findByBillerIdAndFileDateAndBillerFileRef(
UUID billerId, Instant fileDate, String billerFileRef);
}