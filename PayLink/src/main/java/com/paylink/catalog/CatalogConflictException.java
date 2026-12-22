package com.paylink.catalog;

/** Thrown when creating a biller or service whose id already exists. */
public class CatalogConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CatalogConflictException(String message) {
        super(message);
    }
}
