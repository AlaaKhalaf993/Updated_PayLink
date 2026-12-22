package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.aquaco.AquaCoAdapter;
import com.paylink.billers.electroco.ElectroCoAdapter;
import com.paylink.billers.topupnet.TopUpNetAdapter;
import com.paylink.shared.BillerId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class BillerConfigTest {

    @Autowired
    private BillerAdapters adapters;

    @Test
    void everyBillerOfTheCatalogHasItsAdapter() {
        assertThat(adapters.forBiller(new BillerId("ELECTROCO")))
                .isInstanceOf(ElectroCoAdapter.class);
        assertThat(adapters.forBiller(new BillerId("AQUACO")))
                .isInstanceOf(AquaCoAdapter.class);
        assertThat(adapters.forBiller(new BillerId("TOPUPNET")))
                .isInstanceOf(TopUpNetAdapter.class);
    }
}
