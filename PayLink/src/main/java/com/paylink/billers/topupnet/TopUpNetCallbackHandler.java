package com.paylink.billers.topupnet;

import com.paylink.billers.BillerCallbackListener;
import com.paylink.billers.BillerOutcome;
import com.paylink.shared.Reference;
import java.util.Optional;

/**
 * Turns a TopUpNet callback into a call to the payments listener.
 * SUCCESS is CONFIRMED and FAILED is REFUSED. A callback that cannot be read
 * is never passed on, so the payment stays PENDING instead of being refused
 * by mistake. Repeated callbacks are all passed on: payments ignores the
 * ones that arrive after the payment is settled (hard case 6).
 */
public class TopUpNetCallbackHandler {

    private static final String SUCCESS = "SUCCESS";
    private static final String FAILED = "FAILED";

    private final BillerCallbackListener listener;

    public TopUpNetCallbackHandler(BillerCallbackListener listener) {
        this.listener = listener;
    }

    /**
     * Handles one callback body.
     *
     * @return true if the callback was readable and passed on
     */
    public boolean handle(String body) {
        Optional<String> rawReference = TopUpNetJson.field(body, "reference");
        Optional<BillerOutcome> outcome = TopUpNetJson.field(body, "status")
                .flatMap(TopUpNetCallbackHandler::outcomeOf);
        if (rawReference.isEmpty() || outcome.isEmpty()) {
            return false;
        }
        Reference reference;
        try {
            reference = new Reference(rawReference.get());
        } catch (IllegalArgumentException e) {
            return false;
        }
        listener.onBillerResult(reference, outcome.get());
        return true;
    }

    private static Optional<BillerOutcome> outcomeOf(String status) {
        if (SUCCESS.equals(status)) {
            return Optional.of(BillerOutcome.CONFIRMED);
        }
        if (FAILED.equals(status)) {
            return Optional.of(BillerOutcome.REFUSED);
        }
        return Optional.empty();
    }
}
