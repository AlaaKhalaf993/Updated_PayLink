package com.paylink.shared;

public record Reference(String value) {

    public Reference {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Reference value is required");
        }
    }
}