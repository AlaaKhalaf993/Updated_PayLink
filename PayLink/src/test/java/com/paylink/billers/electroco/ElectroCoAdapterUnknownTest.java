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

/**
 * When ElectroCo's answer cannot be trusted, the payment must be UNKNOWN:
 * ElectroCo may have received it (hard case 2, US-13).
 */
class ElectroCoAdapterUnknownTest {

    private FakeElectroCoServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    private ElectroCoAdapter adapterOver(FakeElectroCoServer fake) {
        server = fake;
        return new ElectroCoAdapter(fake.baseUrl(), Duration.ofMillis(300), "test-secret");
    }
        private ElectroCoAdapter adapterOver(FakeElectroCoServer fake, Duration timeout) {
        server = fake;
        return new ElectroCoAdapter(fake.baseUrl(), timeout, "test-secret");
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0002"),
                new BillerId("ELECTROCO"),
                new ServiceId("ELECTRICITY"),
                "M-1",
                Money.of("180.50"));
    }

    @Test
    void slowerThanTheTimeoutMeansUnknown() throws IOException {
        ElectroCoAdapter adapter = adapterOver(new FakeElectroCoServer().respondAfter(1500));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }
        @Test
    void anAnswerAfterTwelveSecondsWithTheRealTenSecondTimeoutMeansUnknown()
            throws IOException {
        ElectroCoAdapter adapter = adapterOver(
                new FakeElectroCoServer().respondAfter(12_000), Duration.ofSeconds(10));

        long start = System.nanoTime();
        BillerOutcome outcome = adapter.pay(payment());
        Duration waited = Duration.ofNanos(System.nanoTime() - start);

        assertThat(outcome).isEqualTo(BillerOutcome.UNKNOWN);
        assertThat(waited).isBetween(Duration.ofSeconds(9), Duration.ofSeconds(12));
    }

    @Test
    void serverErrorMeansUnknown() throws IOException {
        ElectroCoAdapter adapter = adapterOver(new FakeElectroCoServer().respondWith(500, ""));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void invalidJsonMeansUnknown() throws IOException {
        ElectroCoAdapter adapter =
                adapterOver(new FakeElectroCoServer().respondWith(200, "<html>oops</html>"));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void aV1ShapedAnswerIsNotTrustedAnymore() throws IOException {
        ElectroCoAdapter adapter = adapterOver(
                new FakeElectroCoServer().respondWith(200, "{\"status\":\"PAID\"}"));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void anUnrecognisedResultMeansUnknownNotRefused() throws IOException {
        ElectroCoAdapter adapter = adapterOver(
                new FakeElectroCoServer().respondWith(200, "{\"result\":\"PROCESSING\"}"));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }
}
