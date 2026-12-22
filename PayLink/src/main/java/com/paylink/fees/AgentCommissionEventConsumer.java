package com.paylink.fees;

import com.paylink.shared.PaymentEvent;
import com.paylink.shared.broker.RabbitTopologyConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
* Broker adapter for the agent commission: fees also consumes PaymentEvent, so with the broker on
* it needs its own queue on the same exchange. The listener is already idempotent (it checks the
* commissions table and locks the payment row), so a redelivery is harmless.
*/
@Component
@ConditionalOnProperty(name = "paylink.broker.enabled", havingValue = "true")
public class AgentCommissionEventConsumer {

private final AgentCommissionEventListener listener;

public AgentCommissionEventConsumer(AgentCommissionEventListener listener) {
this.listener = listener;
}

@RabbitListener(queues = RabbitTopologyConfig.FEES_QUEUE)
public void onPaymentEvent(PaymentEvent event) {
listener.onPaymentEvent(event);
}
}