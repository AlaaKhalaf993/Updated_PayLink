package com.paylink.billers.aquaco;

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

class AquaCoAdapterTest {

    private HttpServer server;
    private volatile String lastRequestBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respondWith(String xml) {
        server.createContext("/pay", exchange -> {
            lastRequestBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = xml.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/xml");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    private AquaCoAdapter adapter() {
        return new AquaCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(2));
    }

    private static BillerPayment payment() {
        return new BillerPayment(
                new Reference("PAY-0001"),
                new BillerId("AQUACO"),
                new ServiceId("WATER"),
                "ACC-7",
                Money.of("350.00"));
    }

    @Test
    void successCodeMeansConfirmed() {
        respondWith("<PayResponse><ResultCode>00</ResultCode></PayResponse>");

        assertThat(adapter().pay(payment())).isEqualTo(BillerOutcome.CONFIRMED);
    }

    @Test
    void errorCodeMeansRefused() {
        respondWith("<PayResponse><ResultCode>E102</ResultCode></PayResponse>");

        assertThat(adapter().pay(payment())).isEqualTo(BillerOutcome.REFUSED);
    }

    @Test
    void sendsReferenceAccountAndAmountInAquaCoFormat() {
        respondWith("<PayResponse><ResultCode>00</ResultCode></PayResponse>");

        adapter().pay(payment());

        assertThat(lastRequestBody)
                .contains("<Reference>PAY-0001</Reference>")
                .contains("<AccountNumber>ACC-7</AccountNumber>")
                .contains("<Amount>350.00</Amount>");
    }
}
