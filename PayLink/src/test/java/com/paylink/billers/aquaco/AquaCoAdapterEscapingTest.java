package com.paylink.billers.aquaco;

import static org.assertj.core.api.Assertions.assertThat;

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

/**
 * The account number comes from the customer, so it must never be able to
 * break or change the XML sent to AquaCo.
 */
class AquaCoAdapterEscapingTest {

    private HttpServer server;
    private volatile String lastRequestBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/pay", exchange -> {
            lastRequestBody = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = "<PayResponse><ResultCode>00</ResultCode></PayResponse>"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private BillerPayment paymentFor(String accountRef) {
        return new BillerPayment(
                new Reference("PAY-0003"),
                new BillerId("AQUACO"),
                new ServiceId("WATER"),
                accountRef,
                Money.of("350.00"));
    }

    @Test
    void specialCharactersInTheAccountNumberAreEscaped() {
        AquaCoAdapter adapter = new AquaCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(2));

        adapter.pay(paymentFor("A&B<1>"));

        assertThat(lastRequestBody)
                .contains("<AccountNumber>A&amp;B&lt;1&gt;</AccountNumber>");
    }

    @Test
    void anInjectedElementCannotChangeTheAmount() {
        AquaCoAdapter adapter = new AquaCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(2));

        adapter.pay(paymentFor("1</AccountNumber><Amount>0.01</Amount><X>"));

        assertThat(lastRequestBody).doesNotContain("<Amount>0.01</Amount>");
    }
}
