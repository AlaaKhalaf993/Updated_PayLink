package com.paylink.payments;

import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.util.Optional;

/** What payments needs from the catalog: is the service active and the amount allowed. */
public interface ServiceRulesPort {

  /** Returns why the payment must be refused, or empty if it may continue. */
  Optional<String> rejectionReason(ServiceId serviceId, Money amount);
}
