package com.paylink.billers.electroco;

import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillerPayment;
import java.math.BigDecimal;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Builds and reads the JSON that ElectroCo v2 speaks. This is the only class
 * that knows the wire format, so a new ElectroCo version changes this package only.
 */
final class ElectroCoJson {

    private static final JsonMapper MAPPER = new JsonMapper();
    private static final int PIASTER_SCALE = 2;

    private ElectroCoJson() {
    }

    static String paymentRequest(BillerPayment payment) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("transactionRef", payment.reference().value());
        node.put("meter", payment.billerAccountRef());
        node.put("amountPiasters", toPiasters(payment.amount().amount()));
        return MAPPER.writeValueAsString(node);
    }

    static String inquiryRequest(BillInquiry inquiry) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("meter", inquiry.billerAccountRef());
        return MAPPER.writeValueAsString(node);
    }

    /**
     * The result field of an answer, or empty when the answer is not valid
     * JSON or has no known result.
     */
    static Optional<ElectroCoStatus> status(String json) {
        try {
            return MAPPER.readTree(json).path("result").asStringOpt()
                    .flatMap(ElectroCoStatus::parse);
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }

    /**
     * The amount of an answer in pounds, or empty when it is missing or is not
     * a whole number of piasters.
     */
    static Optional<BigDecimal> amountInPounds(String json) {
        try {
            JsonNode node = MAPPER.readTree(json).path("amountPiasters");
            if (!node.isIntegralNumber()) {
                return Optional.empty();
            }
            return Optional.of(BigDecimal.valueOf(node.longValue(), PIASTER_SCALE));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }

    private static long toPiasters(BigDecimal pounds) {
        return pounds.movePointRight(PIASTER_SCALE).longValueExact();
    }
}