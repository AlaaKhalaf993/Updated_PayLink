package com.paylink.reconciliation;
import java.math.BigDecimal;
import java.util.UUID;

/** What reconciliation needs to know about a payment. */
public record PaymentView(UUID paymentId, String status, BigDecimal amount) {
}