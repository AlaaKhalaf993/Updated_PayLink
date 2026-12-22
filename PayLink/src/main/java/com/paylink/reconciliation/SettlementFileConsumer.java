package com.paylink.reconciliation;

import com.paylink.shared.SettlementFileReceived;
import com.paylink.shared.broker.RabbitTopologyConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
* Broker adapter for reconciliation: takes a settlement file off the queue and runs the same
* service the in-process transport calls.
*
* <p>Unlike the notification observer this does not swallow exceptions: the service is already
* idempotent per (biller, file date, file reference), so letting the failure out makes the broker
* retry and finally park the message in the dead-letter queue.
*/
@Component
@ConditionalOnProperty(name = "paylink.broker.enabled", havingValue = "true")
public class SettlementFileConsumer {

private final ReconciliationService service;

public SettlementFileConsumer(ReconciliationService service) {
this.service = service;
}

@RabbitListener(queues = RabbitTopologyConfig.RECONCILIATION_QUEUE)
public void onSettlementFileReceived(SettlementFileReceived event) {
service.reconcile(event);
}
}