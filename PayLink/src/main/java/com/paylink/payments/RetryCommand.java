package com.paylink.payments;

import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerOutcome;
import java.util.Optional;

/** Re-asks a biller about a payment it never answered (FR-13). */
public class RetryCommand {

  private final BillerAdapter biller;
  private final PaymentService payments;

  public RetryCommand(BillerAdapter biller, PaymentService payments) {
    this.biller = biller;
    this.payments = payments;
  }

  /** Returns true when the biller answered and the payment was settled. */
  public boolean execute(Payment payment) {
    Optional<BillerOutcome> answer = biller.status(payment.reference());
    if (answer.isEmpty()) {
      return false;
    }
    payments.resolveUnknown(payment.id(), answer.get() == BillerOutcome.CONFIRMED);
    return true;
  }
}
