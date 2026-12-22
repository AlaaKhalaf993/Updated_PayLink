package com.paylink.payments;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.util.UUID;

/** What the customer asks to pay. */
public record PayCommand(
    UUID accountId,
    BillerId billerId,
    ServiceId serviceId,
    String billerAccountRef,
    Money amount,
    String idempotencyKey,
    UUID agentAccountId) {

  public PayCommand(UUID accountId, BillerId billerId, ServiceId serviceId,
                    String billerAccountRef, Money amount, String idempotencyKey) {
    this(accountId, billerId, serviceId, billerAccountRef, amount, idempotencyKey, null);
  }
}
