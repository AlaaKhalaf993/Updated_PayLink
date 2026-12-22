package com.paylink.catalog;

/** Thrown when a biller or service does not exist. */
public class CatalogNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CatalogNotFoundException(String message) {
        super(message);
    }
}
