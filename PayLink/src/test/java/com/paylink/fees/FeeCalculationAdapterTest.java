package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.payments.FeePort;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "paylink.payments.enabled=false")
class FeeCalculationAdapterTest {
    @Autowired
    private FeePort fees;

    @Test
    void usesTheFixedElectricityAndWaterFees() {
        assertThat(fees.feeFor(new ServiceId("ELECTRICITY"), Money.of("350.00")).amount())
                .isEqualByComparingTo("2.50");
        assertThat(fees.feeFor(new ServiceId("WATER"), Money.of("100.00")).amount())
                .isEqualByComparingTo("2.50");
    }

    @Test
    void appliesMobilePercentageAndMinimumFee() {
        assertThat(fees.feeFor(new ServiceId("MOBILE_TOP_UP"), Money.of("5.00")).amount())
                .isEqualByComparingTo("1.00");
        assertThat(fees.feeFor(new ServiceId("MOBILE_TOP_UP"), Money.of("100.00")).amount())
                .isEqualByComparingTo("1.50");
    }

    @Test
    void appliesTheInternetThresholdInclusively() {
        assertThat(fees.feeFor(new ServiceId("INTERNET"), Money.of("200.00")).amount())
                .isEqualByComparingTo("2.00");
        assertThat(fees.feeFor(new ServiceId("INTERNET"), Money.of("200.01")).amount())
                .isEqualByComparingTo("4.00");
    }
}
