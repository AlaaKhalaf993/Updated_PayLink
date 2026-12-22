package com.paylink.billers.aquaco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillNotFoundException;
import com.paylink.billers.BillerUnavailableException;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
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

class AquaCoAdapterInquiryTest {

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
        server.createContext("/inquiry", handler);
        server.start();
        return new AquaCoAdapter(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofMillis(300));
    }

    private static HttpHandler xml(String body) {
        return exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        };
    }

    private static BillInquiry inquiry() {
        return new BillInquiry(new BillerId("AQUACO"), new ServiceId("WATER"), "ACC-7");
    }

    @Test
    void returnsTheAmountDueWhenTheAccountExists() {
        AquaCoAdapter adapter = adapterWith(xml("<InquiryResponse><ResultCode>00</ResultCode>"
                + "<AmountDue>350.00</AmountDue></InquiryResponse>"));

        BillInfo info = adapter.inquire(inquiry());

        assertThat(info).isEqualTo(new BillInfo("ACC-7", Money.of("350.00")));
    }

    @Test
    void unknownAccountThrowsBillNotFound() {
        AquaCoAdapter adapter = adapterWith(
                xml("<InquiryResponse><ResultCode>E101</ResultCode></InquiryResponse>"));

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillNotFoundException.class);
    }

    @Test
    void slowerThanTheTimeoutThrowsBillerUnavailable() {
        AquaCoAdapter adapter = adapterWith(exchange -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }

    @Test
    void unreadableOrIncompleteAnswerThrowsBillerUnavailable() {
        AquaCoAdapter adapter = adapterWith(xml(
                "<InquiryResponse><ResultCode>00</ResultCode></InquiryResponse>"));

        assertThatThrownBy(() -> adapter.inquire(inquiry()))
                .isInstanceOf(BillerUnavailableException.class);
    }
}
