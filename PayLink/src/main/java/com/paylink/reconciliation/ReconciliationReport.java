package com.paylink.reconciliation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_reports")
public class ReconciliationReport {

@Id
private UUID id;

@Column(name = "settlement_file_id", nullable = false)
private UUID settlementFileId;

@Column(name = "report_date", nullable = false)
private Instant reportDate = Instant.now();

@Column(name = "matched_count", nullable = false)
private int matchedCount;

@Column(name = "mismatch_count", nullable = false)
private int mismatchCount;

@Column(name = "created_at", nullable = false)
private Instant createdAt = Instant.now();

protected ReconciliationReport() {
// for JPA
}

public ReconciliationReport(UUID settlementFileId) {
this.id = UUID.randomUUID();
this.settlementFileId = settlementFileId;
}

public UUID id() {
return id;
}

public UUID settlementFileId() {
return settlementFileId;
}

public Instant reportDate() {
return reportDate;
}

public int matchedCount() {
return matchedCount;
}

public int mismatchCount() {
return mismatchCount;
}

public void recordCounts(int matched, int mismatched) {
this.matchedCount = matched;
this.mismatchCount = mismatched;
}
}