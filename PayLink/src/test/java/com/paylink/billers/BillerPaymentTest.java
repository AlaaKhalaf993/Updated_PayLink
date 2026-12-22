package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import org.junit.jupiter.api.Test;

class BillerPaymentTest {

    private static final Reference REF = new Reference("PAY-0001");
    private static final BillerId BILLER = new BillerId("ELECTROCO");
    private static final ServiceId SERVICE = new ServiceId("ELECTRICITY");

    @Test
    void keepsAllFields() {
        BillerPayment payment =
                new BillerPayment(REF, BILLER, SERVICE, "METER-1", Money.of("250.00"));

        assertThat(payment.reference()).isEqualTo(REF);
        assertThat(payment.billerAccountRef()).isEqualTo("METER-1");
        assertThat(payment.amount()).isEqualTo(Money.of("250.00"));
    }

    @Test
    void rejectsBlankAccountRef() {
        assertThatThrownBy(() ->
                new BillerPayment(REF, BILLER, SERVICE, " ", Money.of("250.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsZeroAmount() {
        assertThatThrownBy(() ->
                new BillerPayment(REF, BILLER, SERVICE, "METER-1", Money.of("0")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingReference() {
        assertThatThrownBy(() ->
                new BillerPayment(null, BILLER, SERVICE, "METER-1", Money.of("250.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}