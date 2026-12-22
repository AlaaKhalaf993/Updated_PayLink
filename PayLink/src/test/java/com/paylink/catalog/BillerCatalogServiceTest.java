package com.paylink.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BillerCatalogServiceTest {
private static BillerService electricity(boolean active) {
        return new BillerService(
                "ELECTRICITY",
                "Electricity bill",
                "ELECTROCO",
                List.of("meterNumber"),
                new BigDecimal("5.00"),
                new BigDecimal("10000.00"),
                active);
    }

    @Test
    void findActiveServiceReturnsServiceWhenBillerAndServiceAreActive() {
        Biller electroCo = new Biller("ELECTROCO", "ElectroCo", true);
        BillerService service = electricity(true);
        BillerCatalog catalog = new BillerCatalog(List.of(electroCo), List.of(service));

        Optional<BillerService> result = catalog.findActiveService("ELECTROCO", "ELECTRICITY");

        assertThat(result).contains(service);
    }

    @Test
    void findActiveServiceReturnsEmptyWhenServiceIsDisabled() {
        Biller electroCo = new Biller("ELECTROCO", "ElectroCo", true);
        BillerCatalog catalog = new BillerCatalog(List.of(electroCo), List.of(electricity(false)));

        assertThat(catalog.findActiveService("ELECTROCO", "ELECTRICITY")).isEmpty();
    }

    @Test
    void findActiveServiceReturnsEmptyWhenBillerIsDisabled() {
        Biller electroCo = new Biller("ELECTROCO", "ElectroCo", false);
        BillerCatalog catalog = new BillerCatalog(List.of(electroCo), List.of(electricity(true)));

        assertThat(catalog.findActiveService("ELECTROCO", "ELECTRICITY")).isEmpty();
    }
}
