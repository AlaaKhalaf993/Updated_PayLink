package com.paylink.accounts.exception;

public class AccountBlockedException extends RuntimeException {

    public AccountBlockedException(String message) {
        super(message);
    }

    public AccountBlockedException() {
        super("Account is blocked.");
    }
}
