package com.paylink.payments;

import com.paylink.shared.PaymentEvent;

/** Sends payment events to other modules. */
public interface PaymentEventPublisher {

  void publish(PaymentEvent event);
}
