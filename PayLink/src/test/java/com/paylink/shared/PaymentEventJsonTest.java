package com.paylink.shared;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentEventJsonTest {

    @Test
    void eventCanBeSerializedAndDeserializedWithoutDerivedFailureProperty() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        PaymentEvent event = new PaymentEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new Reference("REF-JSON-001"),
                Money.of("25.00"),
                "COMPLETED",
                null,
                Instant.parse("2026-12-18T22:00:00Z"));

        String json = mapper.writeValueAsString(event);

        assertThat(json).contains("\"failureReason\"");
        assertThat(json).doesNotContain("\"failure\"");

        PaymentEvent decoded = mapper.readValue(json, PaymentEvent.class);

        assertThat(decoded).isEqualTo(event);
    }
}
