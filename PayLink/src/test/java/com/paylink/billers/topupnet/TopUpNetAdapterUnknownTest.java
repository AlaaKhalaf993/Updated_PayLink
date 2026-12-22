package com.paylink.billers.topupnet;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import com.sun.net.httpserver.HttpHandler;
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

/**
 * When TopUpNet's answer cannot be trusted, the payment must be UNKNOWN:
 * TopUpNet may have received it (hard case 2, US-13).
 */
class TopUpNetAdapterUnknownTest {

    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private TopUpNetAdapter adapterWith(HttpHandler handler) {
        server.createContext("/", handler);
        server.start();
        return new TopUpNetAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofMillis(300));
    }

    private static HttpHandler json(int status, String body) {
        return exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            if (bytes.length == 0) {
                exchange.sendResponseHeaders(status, -1);
                exchange.close();
                return;
            }
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        };
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0002"),
                new BillerId("TOPUPNET"),
                new ServiceId("MOBILE_TOP_UP"),
                "01012345678",
                Money.of("50.00"));
    }

    @Test
    void slowerThanTheTimeoutMeansUnknown() {
        TopUpNetAdapter adapter = adapterWith(exchange -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void serverErrorMeansUnknown() {
        TopUpNetAdapter adapter = adapterWith(json(500, ""));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void invalidJsonMeansUnknown() {
        TopUpNetAdapter adapter = adapterWith(json(200, "<html>oops</html>"));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void answerWithoutStatusMeansUnknown() {
        TopUpNetAdapter adapter = adapterWith(json(200, "{\"message\":\"hello\"}"));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }
@Test
    void anUnrecognisedStatusMeansUnknownNotRefused() {
        TopUpNetAdapter adapter = adapterWith(json(200, "{\"status\":\"PROCESSING\"}"));

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }
}
