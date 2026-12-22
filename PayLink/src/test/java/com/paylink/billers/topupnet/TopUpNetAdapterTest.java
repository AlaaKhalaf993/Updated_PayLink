package com.paylink.billers.topupnet;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TopUpNetAdapterTest {

    private HttpServer server;
    private volatile String lastPath;
    private volatile String lastBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private TopUpNetAdapter adapterAnswering(String json) {
        server.createContext("/", exchange -> {
            lastPath = exchange.getRequestURI().getPath();
            lastBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        return new TopUpNetAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(2));
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0001"),
                new BillerId("TOPUPNET"),
                new ServiceId("MOBILE_TOP_UP"),
                "01012345678",
                Money.of("50.00"));
    }

    @Test
    void acceptedMeansPendingBecauseTheResultComesLaterByCallback() {
        TopUpNetAdapter adapter = adapterAnswering("{\"status\":\"ACCEPTED\"}");

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.PENDING);
    }

    @Test
    void rejectedMeansRefused() {
        TopUpNetAdapter adapter = adapterAnswering("{\"status\":\"REJECTED\"}");

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.REFUSED);
    }

    @Test
    void sendsReferencePhoneAndAmountToTheTopupEndpoint() {
        TopUpNetAdapter adapter = adapterAnswering("{\"status\":\"ACCEPTED\"}");

        adapter.pay(payment());

        assertThat(lastPath).isEqualTo("/topup");
        assertThat(lastBody)
                .contains("\"reference\":\"PAY-0001\"")
                .contains("\"phone\":\"01012345678\"")
                .contains("\"amount\":\"50.00\"");
    }
}
