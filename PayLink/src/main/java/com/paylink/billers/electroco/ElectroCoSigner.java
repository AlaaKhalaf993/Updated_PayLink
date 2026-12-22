package com.paylink.billers.electroco;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signs request bodies for ElectroCo v2: HMAC-SHA256 of the body with the
 * shared secret, written as lowercase hex.
 */
final class ElectroCoSigner {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    ElectroCoSigner(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("ElectroCo secret is required");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    String sign(String body) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            byte[] signature = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(signature);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Cannot sign the ElectroCo request", e);
        }
    }
}