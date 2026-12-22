package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BillerOutcomeTest {

    @Test
    void hasExactlyTheFourOutcomesOfTheArchitecture() {
        assertThat(BillerOutcome.values()).containsExactly(
                BillerOutcome.CONFIRMED,
                BillerOutcome.REFUSED,
                BillerOutcome.PENDING,
                BillerOutcome.UNKNOWN);
    }

    @Test
    void confirmedAndRefusedAreFinal() {
        assertThat(BillerOutcome.CONFIRMED.isFinal()).isTrue();
        assertThat(BillerOutcome.REFUSED.isFinal()).isTrue();
    }

    @Test
    void pendingAndUnknownAreNotFinal() {
        assertThat(BillerOutcome.PENDING.isFinal()).isFalse();
        assertThat(BillerOutcome.UNKNOWN.isFinal()).isFalse();
    }

    @Test
    void pendingAndUnknownNeedFollowUp() {
        assertThat(BillerOutcome.PENDING.requiresFollowUp()).isTrue();
        assertThat(BillerOutcome.UNKNOWN.requiresFollowUp()).isTrue();
        assertThat(BillerOutcome.CONFIRMED.requiresFollowUp()).isFalse();
        assertThat(BillerOutcome.REFUSED.requiresFollowUp()).isFalse();
    }
}