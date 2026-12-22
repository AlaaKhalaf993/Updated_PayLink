package com.paylink.reconciliation;

import java.util.UUID;

/** Thrown when a report id does not exist. */
public class ReconciliationNotFoundException extends RuntimeException {

    public ReconciliationNotFoundException(UUID reportId) {
        super("No reconciliation report with id " + reportId);
    }
}
