package com.paylink.shared;

public record BillerId(String value) {

    public BillerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("BillerId value is required");
        }
    }
}
