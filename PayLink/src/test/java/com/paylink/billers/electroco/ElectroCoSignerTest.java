package com.paylink.billers.electroco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ElectroCoSignerTest {

    @Test
    void signsTheBodyWithHmacSha256AsLowercaseHex() {
        ElectroCoSigner signer = new ElectroCoSigner("key");

        String signature = signer.sign("The quick brown fox jumps over the lazy dog");

        assertThat(signature)
                .isEqualTo("f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8");
    }

    @Test
    void differentBodiesGiveDifferentSignatures() {
        ElectroCoSigner signer = new ElectroCoSigner("key");

        assertThat(signer.sign("a")).isNotEqualTo(signer.sign("b"));
    }

    @Test
    void rejectsABlankSecret() {
        assertThatThrownBy(() -> new ElectroCoSigner(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
