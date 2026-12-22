package com.paylink.billers.electroco;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ElectroCoAdapterTest {

    private static final String SECRET = "test-secret";

    private FakeElectroCoServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    private ElectroCoAdapter adapterAnswering(String json) throws IOException {
        server = new FakeElectroCoServer().respondWith(200, json);
        return new ElectroCoAdapter(server.baseUrl(), Duration.ofSeconds(2), SECRET);
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0001"),
                new BillerId("ELECTROCO"),
                new ServiceId("ELECTRICITY"),
                "M-1",
                Money.of("180.50"));
    }

    @Test
    void paidMeansConfirmed() throws IOException {
        ElectroCoAdapter adapter = adapterAnswering("{\"result\":\"PAID\"}");

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.CONFIRMED);
    }

    @Test
    void rejectedMeansRefused() throws IOException {
        ElectroCoAdapter adapter = adapterAnswering("{\"result\":\"REJECTED\"}");

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.REFUSED);
    }

    @Test
    void sendsTheV2FieldNamesAndTheAmountInPiasters() throws IOException {
        ElectroCoAdapter adapter = adapterAnswering("{\"result\":\"PAID\"}");

        adapter.pay(payment());

        assertThat(server.lastPath()).isEqualTo("/v2/payments");
        assertThat(server.lastBody())
                .contains("\"transactionRef\":\"PAY-0001\"")
                .contains("\"meter\":\"M-1\"")
                .contains("\"amountPiasters\":18050")
                .doesNotContain("\"amount\":")
                .doesNotContain("meterNumber");
    }

    @Test
    void signsTheRequestBodyWithTheSharedSecret() throws IOException {
        ElectroCoAdapter adapter = adapterAnswering("{\"result\":\"PAID\"}");

        adapter.pay(payment());

        assertThat(server.lastSignature())
                .isEqualTo(new ElectroCoSigner(SECRET).sign(server.lastBody()));
    }
}