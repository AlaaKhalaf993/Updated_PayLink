package com.paylink.billers.aquaco;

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
 * When AquaCo's answer cannot be trusted, the payment must be UNKNOWN:
 * the biller may have received it (hard case 2, US-13).
 */
class AquaCoAdapterUnknownTest {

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

    private AquaCoAdapter adapterWith(HttpHandler handler) {
        server.createContext("/pay", handler);
        server.start();
        return new AquaCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofMillis(300));
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0002"),
                new BillerId("AQUACO"),
                new ServiceId("WATER"),
                "ACC-7",
                Money.of("350.00"));
    }

    @Test
    void slowerThanTheTimeoutMeansUnknown() {
        AquaCoAdapter adapter = adapterWith(exchange -> {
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
    void unreadableAnswerMeansUnknown() {
        AquaCoAdapter adapter = adapterWith(exchange -> {
            byte[] body = "<html>oops</html>".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }

    @Test
    void serverErrorMeansUnknown() {
        AquaCoAdapter adapter = adapterWith(exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });

        assertThat(adapter.pay(payment())).isEqualTo(BillerOutcome.UNKNOWN);
    }
}
