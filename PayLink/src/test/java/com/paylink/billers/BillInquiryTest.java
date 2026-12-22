package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.BillerId;
import com.paylink.shared.ServiceId;
import org.junit.jupiter.api.Test;

class BillInquiryTest {

    @Test
    void keepsAllFields() {
        BillInquiry inquiry = new BillInquiry(
                new BillerId("AQUACO"), new ServiceId("WATER"), "ACC-7");

        assertThat(inquiry.billerAccountRef()).isEqualTo("ACC-7");
    }

    @Test
    void rejectsBlankAccountRef() {
        assertThatThrownBy(() -> new BillInquiry(
                new BillerId("AQUACO"), new ServiceId("WATER"), ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}