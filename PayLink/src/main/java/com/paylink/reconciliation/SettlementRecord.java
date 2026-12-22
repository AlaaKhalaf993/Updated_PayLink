package com.paylink.reconciliation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "settlement_records")
public class SettlementRecord {

@Id
private UUID id;

@Column(name = "settlement_file_id", nullable = false)
private UUID settlementFileId;

@Column(name = "payment_id")
private UUID paymentId;

@Column(name = "biller_reference", nullable = false, length = 100)
private String billerReference;

@Column(name = "amount", nullable = false)
private BigDecimal amount;

@Column(name = "biller_status", nullable = false, length = 30)
private String billerStatus;

protected SettlementRecord() {
// for JPA
}

public SettlementRecord(UUID settlementFileId, String billerReference, BigDecimal amount,
String billerStatus) {
this.id = UUID.randomUUID();
this.settlementFileId = settlementFileId;
this.billerReference = billerReference;
this.amount = amount;
this.billerStatus = billerStatus;
}

public UUID id() {
return id;
}

public UUID settlementFileId() {
return settlementFileId;
}

public UUID paymentId() {
return paymentId;
}

public String billerReference() {
return billerReference;
}

public BigDecimal amount() {
return amount;
}

public String billerStatus() {
return billerStatus;
}

public void linkToPayment(UUID paymentId) {
this.paymentId = paymentId;
}
}