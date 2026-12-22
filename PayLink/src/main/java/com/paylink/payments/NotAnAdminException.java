package com.paylink.payments;

import java.util.UUID;

public class NotAnAdminException extends RuntimeException {

  public NotAnAdminException(UUID actor) {
    super("Account " + actor + " is not an admin");
  }
}
