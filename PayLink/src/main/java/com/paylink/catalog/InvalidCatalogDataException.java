package com.paylink.catalog;

/** Thrown when catalog data breaks a business rule (e.g. min amount above max amount). */
public class InvalidCatalogDataException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidCatalogDataException(String message) {
        super(message);
    }
}
