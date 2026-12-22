package com.paylink.payments;

import static com.paylink.payments.PaymentStatus.COMPLETED;
import static com.paylink.payments.PaymentStatus.FAILED;
import static com.paylink.payments.PaymentStatus.FUNDS_HELD;
import static com.paylink.payments.PaymentStatus.INITIATED;
import static com.paylink.payments.PaymentStatus.REFUNDED;
import static com.paylink.payments.PaymentStatus.REJECTED;
import static com.paylink.payments.PaymentStatus.SENT_TO_BILLER;
import static com.paylink.payments.PaymentStatus.UNKNOWN;
import static com.paylink.payments.PaymentTrigger.BILLER_CONFIRMED;
import static com.paylink.payments.PaymentTrigger.BILLER_REFUSED;
import static com.paylink.payments.PaymentTrigger.CHECKS_FAILED;
import static com.paylink.payments.PaymentTrigger.HOLD_PLACED;
import static com.paylink.payments.PaymentTrigger.HOLD_RELEASED;
import static com.paylink.payments.PaymentTrigger.REQUEST_SENT;
import static com.paylink.payments.PaymentTrigger.TIMEOUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class PaymentStateMachineTest {

    /** One allowed transition from brief section 2.5. */
    record Step(PaymentStatus from, PaymentTrigger trigger, PaymentStatus to) {
    }

    /** The 9 transitions of the brief. Nothing else is allowed. */
    private static final List<Step> ALLOWED = List.of(
            new Step(INITIATED, HOLD_PLACED, FUNDS_HELD),
            new Step(INITIATED, CHECKS_FAILED, REJECTED),
            new Step(FUNDS_HELD, REQUEST_SENT, SENT_TO_BILLER),
            new Step(SENT_TO_BILLER, BILLER_CONFIRMED, COMPLETED),
            new Step(SENT_TO_BILLER, BILLER_REFUSED, FAILED),
            new Step(SENT_TO_BILLER, TIMEOUT, UNKNOWN),
            new Step(UNKNOWN, BILLER_CONFIRMED, COMPLETED),
            new Step(UNKNOWN, BILLER_REFUSED, FAILED),
            new Step(FAILED, HOLD_RELEASED, REFUNDED));

    static Stream<Step> allowedSteps() {
        return ALLOWED.stream();
    }

    static Stream<Arguments> forbiddenPairs() {
        return Arrays.stream(PaymentStatus.values())
                .flatMap(status -> Arrays.stream(PaymentTrigger.values())
                        .filter(trigger -> ALLOWED.stream()
                                .noneMatch(step -> step.from() == status && step.trigger() == trigger))
                        .map(trigger -> Arguments.of(status, trigger)));
    }

    @ParameterizedTest(name = "allowed: {0}")
    @MethodSource("allowedSteps")
    void allowedTransitionMovesToTheExpectedState(Step step) {
        assertThat(PaymentStateMachine.next(step.from(), step.trigger())).isEqualTo(step.to());
    }

    @ParameterizedTest(name = "forbidden: {0} + {1}")
    @MethodSource("forbiddenPairs")
    void everyOtherTransitionIsRejected(PaymentStatus from, PaymentTrigger trigger) {
        assertThatThrownBy(() -> PaymentStateMachine.next(from, trigger))
                .isInstanceOf(IllegalPaymentTransitionException.class);
    }

    @ParameterizedTest(name = "final state {0} has no exit")
    @EnumSource(value = PaymentStatus.class, names = {"COMPLETED", "REJECTED", "REFUNDED"})
    void finalStatesHaveNoExit(PaymentStatus finalState) {
        for (PaymentTrigger trigger : PaymentTrigger.values()) {
            assertThatThrownBy(() -> PaymentStateMachine.next(finalState, trigger))
                    .isInstanceOf(IllegalPaymentTransitionException.class);
        }
    }

    @Test
    void completedPaymentCannotBecomeFailed() {
        assertThatThrownBy(() -> PaymentStateMachine.next(COMPLETED, BILLER_REFUSED))
                .isInstanceOf(IllegalPaymentTransitionException.class);
    }

    @Test
    void unknownPaymentIsNeverRefundedAutomatically() {
        assertThatThrownBy(() -> PaymentStateMachine.next(UNKNOWN, HOLD_RELEASED))
                .isInstanceOf(IllegalPaymentTransitionException.class);
    }
}