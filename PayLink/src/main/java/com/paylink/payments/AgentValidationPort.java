package com.paylink.payments;

import java.util.UUID;

/** Validates agent attribution without coupling payments to account persistence. */
public interface AgentValidationPort {

    boolean isAgent(UUID accountId);
}
