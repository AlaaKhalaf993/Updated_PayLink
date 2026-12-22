package com.paylink.shared;

import java.util.UUID;

/** Public authorization query for modules that perform administrator-only actions. */
public interface AdminActorAuthorizationPort {

    boolean isAdministrator(UUID actorId);
}
