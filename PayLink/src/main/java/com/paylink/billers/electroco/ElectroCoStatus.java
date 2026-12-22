package com.paylink.billers.electroco;
import java.util.Optional;

import java.util.Optional;

/**
 * The result values ElectroCo v2 puts in its answers.
 */
enum ElectroCoStatus {
    OK,
    NOT_FOUND,
    PAID,
    REJECTED;

    static Optional<ElectroCoStatus> parse(String value) {
        for (ElectroCoStatus status : values()) {
            if (status.name().equals(value)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}