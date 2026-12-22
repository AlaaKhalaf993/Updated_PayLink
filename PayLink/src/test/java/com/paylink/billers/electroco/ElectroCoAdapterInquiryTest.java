package com.paylink.billers.electroco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillNotFoundException;
import com.paylink.billers.BillerUnavailableException;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ElectroCoAdapterInquiryTest {

    private static final String SECRET = "test-secret";

    private FakeElectroCoServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    private ElectroCoAdapter adapterOver(FakeElectroCoServer fake) {
        server = fake;
        return new ElectroCoAdapter(fake.baseUrl(), Duration.ofMillis(300), SECRET);
    }

    private ElectroCoAdapter adapterAnswering(String json) throws IOException {
        return adapterOver(new FakeElectroCoServer().respondWith(200, json));
    }

    private static BillInquiry inquiry() {
        return new BillInquiry(
                new BillerId("ELECTROCO"), new ServiceId("ELECTRICITY"), "M-1");
    }

    @Test
    void convertsThePiastersAnswerToPounds() throws IOException {
        ElectroCoAdapter adapter =
                adapterAnswering("{\"result\":\"OK\",\"amountPiasters\":18050}");

        BillInfo info = adapter.inquire(inquiry());

        assertThat(info).isEqualTo(new BillInfo("M-1", Money.of("180.50")));
    }

    @Test
    void sendsTheMeterToTheV2InquiryEndpointSigned() throws IOException {
        ElectroCoAdapter adapter =
                adapterAnswering("{\"result\":\"OK\",\"amountPiasters\":18050}");

        adapter.inquire(inquiry());

        assertThat(server.lastPath()).isEqualTo("/v2/inquiry");
        assertThat(server.lastBody()).contains("\"meter\":\"M-1\"");
        assertThat(server.lastSignature())
                .isEqualTo(new ElectroCoSigner(SECRET).sign(server.lastBody()));
    }

    @Test
    void unknownMeterThrowsBillNotFound() throws IOException {
        ElectroCoAdapter adapter = adapterAnswering("{\"result\":\"NOT_FOUND\"}");

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillNotFoundException.class);
    }

    @Test
    void slowerThanTheTimeoutThrowsBillerUnavailable() throws IOException {
        ElectroCoAdapter adapter = adapterOver(new FakeElectroCoServer().respondAfter(1500));

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }

    @Test
    void anAnswerWithoutAnAmountThrowsBillerUnavailable() throws IOException {
        ElectroCoAdapter adapter = adapterAnswering("{\"result\":\"OK\"}");

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }

    @Test
    void anAmountThatIsNotAWholeNumberOfPiastersThrowsBillerUnavailable() throws IOException {
        ElectroCoAdapter adapter =
                adapterAnswering("{\"result\":\"OK\",\"amountPiasters\":\"abc\"}");

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }
}