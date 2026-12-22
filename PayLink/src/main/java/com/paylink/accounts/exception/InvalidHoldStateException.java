package com.paylink.accounts.exception;

public class InvalidHoldStateException extends RuntimeException {

    public InvalidHoldStateException(String message) {
        super(message);
    }

    public InvalidHoldStateException() {
        super("Invalid hold state.");
    }
}
