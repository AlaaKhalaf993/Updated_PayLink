package com.paylink.shared;

public record ServiceId(String value) {

    public ServiceId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("ServiceId value is required");
        }
    }
}