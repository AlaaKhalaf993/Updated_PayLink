package com.paylink.reconciliation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "settlement_files")
public class SettlementFile {

@Id
private UUID id;

@Column(name = "biller_id", nullable = false)
private UUID billerId;

@Column(name = "file_date", nullable = false)
private Instant fileDate;

@Column(name = "biller_file_ref", nullable = false, length = 100)
private String billerFileRef;

@Column(name = "received_at", nullable = false)
private Instant receivedAt = Instant.now();

protected SettlementFile() {
// for JPA
}

public SettlementFile(UUID billerId, Instant fileDate, String billerFileRef) {
this.id = UUID.randomUUID();
this.billerId = billerId;
this.fileDate = fileDate;
this.billerFileRef = billerFileRef;
}

public UUID id() {
return id;
}

public UUID billerId() {
return billerId;
}

public Instant fileDate() {
return fileDate;
}

public String billerFileRef() {
return billerFileRef;
}

public Instant receivedAt() {
return receivedAt;
}
}
