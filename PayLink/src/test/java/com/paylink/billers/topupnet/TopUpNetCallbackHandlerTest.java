package com.paylink.billers.topupnet;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.BillerCallbackListener;
import com.paylink.billers.BillerOutcome;
import com.paylink.shared.Reference;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TopUpNetCallbackHandlerTest {

    private record Call(Reference reference, BillerOutcome outcome) {
    }

    private final List<Call> calls = new ArrayList<>();

    private final BillerCallbackListener listener =
            (reference, outcome) -> calls.add(new Call(reference, outcome));

    private final TopUpNetCallbackHandler handler = new TopUpNetCallbackHandler(listener);

    @Test
    void successBecomesConfirmed() {
        boolean handled = handler.handle("{\"reference\":\"PAY-0001\",\"status\":\"SUCCESS\"}");

        assertThat(handled).isTrue();
        assertThat(calls).containsExactly(
                new Call(new Reference("PAY-0001"), BillerOutcome.CONFIRMED));
    }

    @Test
    void failedBecomesRefused() {
        boolean handled = handler.handle("{\"reference\":\"PAY-0001\",\"status\":\"FAILED\"}");

        assertThat(handled).isTrue();
        assertThat(calls).containsExactly(
                new Call(new Reference("PAY-0001"), BillerOutcome.REFUSED));
    }

    @Test
    void aRepeatedCallbackIsPassedOnEveryTimeAndPaymentsDecidesToIgnoreIt() {
        String body = "{\"reference\":\"PAY-0001\",\"status\":\"SUCCESS\"}";

        handler.handle(body);
        handler.handle(body);

        assertThat(calls).hasSize(2);
    }

    @Test
    void invalidJsonIsNotPassedOn() {
        assertThat(handler.handle("<html>oops</html>")).isFalse();
        assertThat(calls).isEmpty();
    }

    @Test
    void aCallbackWithoutAReferenceIsNotPassedOn() {
        assertThat(handler.handle("{\"status\":\"SUCCESS\"}")).isFalse();
        assertThat(calls).isEmpty();
    }

    @Test
    void anUnknownStatusIsNotTurnedIntoRefused() {
        assertThat(handler.handle("{\"reference\":\"PAY-0001\",\"status\":\"WHATEVER\"}"))
                .isFalse();
        assertThat(calls).isEmpty();
    }
}