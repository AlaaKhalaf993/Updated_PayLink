package com.paylink.reconciliation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_differences")
public class ReconciliationDifference {

@Id
private UUID id;

@Column(name = "reconciliation_report_id", nullable = false)
private UUID reconciliationReportId;

@Column(name = "settlement_record_id")
private UUID settlementRecordId;

@Column(name = "payment_id")
private UUID paymentId;

@Enumerated(EnumType.STRING)
@Column(name = "difference_type", nullable = false, length = 30)
private DifferenceKind differenceType;

@Column(name = "flagged_for_review", nullable = false)
private boolean flaggedForReview = true;

protected ReconciliationDifference() {
// for JPA
}

private ReconciliationDifference(UUID reportId, UUID recordId, UUID paymentId, DifferenceKind kind) {
this.id = UUID.randomUUID();
this.reconciliationReportId = reportId;
this.settlementRecordId = recordId;
this.paymentId = paymentId;
this.differenceType = kind;
}

public static ReconciliationDifference of(UUID reportId, UUID recordId, UUID paymentId,
DifferenceKind kind) {
return new ReconciliationDifference(reportId, recordId, paymentId, kind);
}

public UUID id() {
return id;
}

public UUID reconciliationReportId() {
return reconciliationReportId;
}

public UUID settlementRecordId() {
return settlementRecordId;
}

public UUID paymentId() {
return paymentId;
}

public DifferenceKind differenceType() {
return differenceType;
}

public boolean flaggedForReview() {
return flaggedForReview;
}
}