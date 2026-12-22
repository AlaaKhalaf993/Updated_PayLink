package com.paylink.payments;

import com.paylink.shared.Money;
import java.util.UUID;

/** What payments needs from the accounts module. */
public interface WalletPort {

  /** Reserves the money. Returns false if the available balance is too low. */
  boolean placeHold(UUID accountId, UUID paymentId, Money total);

  void captureHold(UUID paymentId);

  void releaseHold(UUID paymentId);
}
