package com.paylink.shared;

import java.util.Optional;
import java.util.UUID;

/**
 * Where to reach a customer. The accounts module owns the data and implements this, so a module
 * that needs to notify somebody asks here instead of importing accounts.
 */
public interface AccountContacts {

    Optional<String> mobileNumber(UUID accountId);

    Optional<String> email(UUID accountId);
}
