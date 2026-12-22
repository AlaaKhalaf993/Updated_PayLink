package com.paylink.catalog;

/** Raised when the supplied actor is not an existing catalog administrator. */
public class CatalogAuthorizationException extends RuntimeException {

    public CatalogAuthorizationException(String message) {
        super(message);
    }
}
