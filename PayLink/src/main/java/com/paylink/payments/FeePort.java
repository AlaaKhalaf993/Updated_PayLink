package com.paylink.payments;

import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;

/** What payments needs from the fees module. */
public interface FeePort {

  Money feeFor(ServiceId serviceId, Money amount);
}
