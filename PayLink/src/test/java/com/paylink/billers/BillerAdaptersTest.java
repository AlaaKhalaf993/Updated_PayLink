package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BillerAdaptersTest {

    private static final BillerId ELECTRO = new BillerId("ELECTROCO");
    private static final BillerId AQUA = new BillerId("AQUACO");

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
    void forBillerReturnsTheAdapterRegisteredForThatBiller() {
        BillerAdapter electro = adapterAnswering(BillerOutcome.CONFIRMED);
        BillerAdapter aqua = adapterAnswering(BillerOutcome.REFUSED);
        BillerAdapters adapters = new BillerAdapters(Map.of(ELECTRO, electro, AQUA, aqua));

        assertThat(adapters.forBiller(ELECTRO)).isSameAs(electro);
        assertThat(adapters.forBiller(AQUA)).isSameAs(aqua);
    }

    @Test
    void forBillerThrowsWhenTheBillerHasNoAdapter() {
        BillerAdapters adapters = new BillerAdapters(Map.of());

        assertThatThrownBy(() -> adapters.forBiller(ELECTRO))
                .isInstanceOf(UnknownBillerException.class)
                .hasMessageContaining("ELECTROCO");
    }
}
