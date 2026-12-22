package com.paylink.shared;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
* Published by billers when a settlement file has been parsed.
* Consumed by reconciliation. Lives in shared so no module imports another module.
*/
public record SettlementFileReceived(UUID billerId, Instant fileDate, String fileRef,
List<SettlementLine> lines) {

public SettlementFileReceived {
if (billerId == null) {
throw new IllegalArgumentException("billerId is required");
}
if (fileDate == null) {
throw new IllegalArgumentException("fileDate is required");
}
if (fileRef == null || fileRef.isBlank()) {
throw new IllegalArgumentException("fileRef is required");
}
if (lines == null || lines.isEmpty()) {
throw new IllegalArgumentException("lines are required");
}
lines = List.copyOf(lines);
}

/** One line of a biller settlement file. */
public record SettlementLine(String billerReference, BigDecimal amount, String billerStatus) {

public SettlementLine {
if (billerReference == null || billerReference.isBlank()) {
throw new IllegalArgumentException("billerReference is required");
}
if (amount == null) {
throw new IllegalArgumentException("amount is required");
}
if (billerStatus == null || billerStatus.isBlank()) {
throw new IllegalArgumentException("billerStatus is required");
}
}
}
}