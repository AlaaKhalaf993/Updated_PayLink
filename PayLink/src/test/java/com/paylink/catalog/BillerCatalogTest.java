package com.paylink.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BillerCatalogTest {

    @Test
    void findBillerReturnsBillerWhenCodeExists() {
        Biller electroCo = new Biller("ELECTROCO", "ElectroCo", true);
        BillerCatalog catalog = new BillerCatalog(List.of(electroCo));

        Optional<Biller> result = catalog.findBiller("ELECTROCO");

        assertThat(result).contains(electroCo);
    }

    @Test
    void findActiveBillerReturnsEmptyWhenBillerIsDisabled() {
        Biller aquaCo = new Biller("AQUACO", "AquaCo", false);
        BillerCatalog catalog = new BillerCatalog(List.of(aquaCo));

        Optional<Biller> result = catalog.findActiveBiller("AQUACO");

        assertThat(result).isEmpty();
    }

    @Test
    void findActiveBillerReturnsEmptyWhenCodeIsUnknown() {
        BillerCatalog catalog = new BillerCatalog(List.of());

        Optional<Biller> result = catalog.findActiveBiller("UNKNOWN");

        assertThat(result).isEmpty();
    }
}
