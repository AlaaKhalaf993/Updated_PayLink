package com.paylink.payments;

/** The eight payment states. Each one knows which triggers it accepts. */
public enum PaymentStates implements PaymentState {

    INITIATED(PaymentStatus.INITIATED) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return switch (trigger) {
                case HOLD_PLACED -> FUNDS_HELD;
                case CHECKS_FAILED -> REJECTED;
                default -> reject(trigger);
            };
        }
    },
    FUNDS_HELD(PaymentStatus.FUNDS_HELD) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return trigger == PaymentTrigger.REQUEST_SENT ? SENT_TO_BILLER : reject(trigger);
        }
    },
    SENT_TO_BILLER(PaymentStatus.SENT_TO_BILLER) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return switch (trigger) {
                case BILLER_CONFIRMED -> COMPLETED;
                case BILLER_REFUSED -> FAILED;
                case TIMEOUT -> UNKNOWN;
                default -> reject(trigger);
            };
        }
    },
    UNKNOWN(PaymentStatus.UNKNOWN) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return switch (trigger) {
                case BILLER_CONFIRMED -> COMPLETED;
                case BILLER_REFUSED -> FAILED;
                default -> reject(trigger);
            };
        }
    },
    FAILED(PaymentStatus.FAILED) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return trigger == PaymentTrigger.HOLD_RELEASED ? REFUNDED : reject(trigger);
        }
    },
    COMPLETED(PaymentStatus.COMPLETED) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return reject(trigger);
        }
    },
    REJECTED(PaymentStatus.REJECTED) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return reject(trigger);
        }
    },
    REFUNDED(PaymentStatus.REFUNDED) {
        @Override
        public PaymentState next(PaymentTrigger trigger) {
            return reject(trigger);
        }
    };

    private final PaymentStatus status;

    PaymentStates(PaymentStatus status) {
        this.status = status;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    /** Looks up the state object for a status. */
    public static PaymentState of(PaymentStatus status) {
        return valueOf(status.name());
    }

    PaymentState reject(PaymentTrigger trigger) {
        throw new IllegalPaymentTransitionException(status, trigger);
    }
}