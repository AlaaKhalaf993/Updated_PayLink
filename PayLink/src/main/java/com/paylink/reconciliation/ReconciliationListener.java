package com.paylink.reconciliation;

import com.paylink.shared.SettlementFileReceived;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Observer: runs reconciliation after the settlement file event is published. */
@Component
public class ReconciliationListener {

private static final Logger log = LoggerFactory.getLogger(ReconciliationListener.class);

private final ReconciliationService service;

public ReconciliationListener(ReconciliationService service) {
this.service = service;
}

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
public void onSettlementFileReceived(SettlementFileReceived event) {
try {
service.reconcile(event);
} catch (RuntimeException e) {
log.warn("Reconciliation failed for biller {} on {}: {}", event.billerId(),
event.fileDate(), e.toString());
}
}
}
