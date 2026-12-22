package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Hard case 8: a new biller is added by registering one more adapter.
 * No existing class changes.
 */
class NewBillerTest {

    private static final BillerId ELECTRO = new BillerId("ELECTROCO");
    private static final BillerId NETCO = new BillerId("NETCO");

    private static BillerAdapter adapterAnswering(BillerOutcome outcome) {
        return new BillerAdapter() {
            @Override
            public BillInfo inquire(BillInquiry inquiry) {
                return new BillInfo(inquiry.billerAccountRef(), Money.of("10.00"));
            }

            @Override
            public BillerOutcome pay(BillerPayment payment) {
                return outcome;
            }
        };
    }

    @Test
    void aNewBillerIsAddedByRegisteringOneMoreAdapter() {
        BillerAdapter electro = adapterAnswering(BillerOutcome.CONFIRMED);
        BillerAdapter netco = adapterAnswering(BillerOutcome.REFUSED);
        Map<BillerId, BillerAdapter> registry = new HashMap<>();
        registry.put(ELECTRO, electro);

        registry.put(NETCO, netco);
        BillerAdapters adapters = new BillerAdapters(registry);

        assertThat(adapters.forBiller(NETCO)).isSameAs(netco);
        assertThat(adapters.forBiller(ELECTRO)).isSameAs(electro);
    }

    @Test
    void aBillerThatWasNeverRegisteredStillFails() {
        BillerAdapters adapters =
                new BillerAdapters(Map.of(ELECTRO, adapterAnswering(BillerOutcome.CONFIRMED)));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> adapters.forBiller(NETCO))
                .isInstanceOf(UnknownBillerException.class);
    }
}