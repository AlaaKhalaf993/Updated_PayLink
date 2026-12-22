package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.Money;
import org.junit.jupiter.api.Test;

class BillInfoTest {

    @Test
    void keepsAccountRefAndAmountDue() {
        BillInfo info = new BillInfo("METER-1", Money.of("180.50"));

        assertThat(info.billerAccountRef()).isEqualTo("METER-1");
        assertThat(info.amountDue()).isEqualTo(Money.of("180.50"));
    }

    @Test
    void rejectsBlankAccountRef() {
        assertThatThrownBy(() -> new BillInfo(" ", Money.of("180.50")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingAmount() {
        assertThatThrownBy(() -> new BillInfo("METER-1", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
