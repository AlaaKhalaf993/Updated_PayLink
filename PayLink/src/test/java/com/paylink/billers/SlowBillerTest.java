package com.paylink.billers;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.billers.aquaco.AquaCoAdapter;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Hard case 2: a biller that answers too slowly gives UNKNOWN, never a
 * refusal, so payments keeps the hold and does not refund.
 */
class SlowBillerTest {

    private HttpServer server;

    @BeforeEach
    void startSlowServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/pay", exchange -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void aSlowBillerGivenByTheFactoryAnswersUnknown() {
        BillerId aqua = new BillerId("AQUACO");
        BillerAdapters adapters = new BillerAdapters(Map.of(aqua,
                new AquaCoAdapter("http://127.0.0.1:" + server.getAddress().getPort(),
                        Duration.ofMillis(300))));
        BillerPayment payment = new BillerPayment(new Reference("PAY-0100"), aqua,
                new ServiceId("WATER"), "ACC-7", Money.of("350.00"));

        assertThat(adapters.forBiller(aqua).pay(payment)).isEqualTo(BillerOutcome.UNKNOWN);
    }
}
