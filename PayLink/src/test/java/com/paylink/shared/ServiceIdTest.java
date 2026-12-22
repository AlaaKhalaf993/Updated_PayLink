package com.paylink.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ServiceIdTest {

    @Test
    void idsWithTheSameValueAreEqual() {
        assertThat(new ServiceId("ELECTRICITY")).isEqualTo(new ServiceId("ELECTRICITY"));
    }

    @Test
    void rejectsBlankValue() {
        assertThatThrownBy(() -> new ServiceId(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullValue() {
        assertThatThrownBy(() -> new ServiceId(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}