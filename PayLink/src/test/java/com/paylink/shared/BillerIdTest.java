package com.paylink.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BillerIdTest {

    @Test
    void idsWithTheSameValueAreEqual() {
        assertThat(new BillerId("ELECTROCO")).isEqualTo(new BillerId("ELECTROCO"));
    }

    @Test
    void rejectsBlankValue() {
        assertThatThrownBy(() -> new BillerId(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullValue() {
        assertThatThrownBy(() -> new BillerId(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}