package com.paylink.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ReferenceTest {

    @Test
    void referencesWithTheSameValueAreEqual() {
        assertThat(new Reference("PAY-0001")).isEqualTo(new Reference("PAY-0001"));
    }

    @Test
    void rejectsBlankValue() {
        assertThatThrownBy(() -> new Reference(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullValue() {
        assertThatThrownBy(() -> new Reference(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
