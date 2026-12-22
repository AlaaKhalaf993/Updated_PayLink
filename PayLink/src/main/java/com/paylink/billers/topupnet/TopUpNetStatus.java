package com.paylink.billers.topupnet;

import java.util.Optional;

/**
 * The status values TopUpNet puts in its answers.
 */
enum TopUpNetStatus {
    ACCEPTED,
    REJECTED;

    static Optional<TopUpNetStatus> parse(String value) {
        for (TopUpNetStatus status : values()) {
            if (status.name().equals(value)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}