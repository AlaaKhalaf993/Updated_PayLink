package com.paylink.billers.electroco;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * A tiny ElectroCo stand-in for tests. It records the last request it received.
 */
final class FakeElectroCoServer {

    private final HttpServer server;
    private volatile String lastPath;
    private volatile String lastBody;
    private volatile String lastSignature;

    FakeElectroCoServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    }

    FakeElectroCoServer respondWith(int status, String body) {
        server.createContext("/", exchange -> {
            record(exchange);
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
        });
        server.start();
        return this;
    }

    FakeElectroCoServer respondAfter(long millis) {
        server.createContext("/", exchange -> {
            record(exchange);
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        return this;
    }

    private void record(HttpExchange exchange) throws IOException {
        lastPath = exchange.getRequestURI().getPath();
        lastSignature = exchange.getRequestHeaders().getFirst("X-Signature");
        lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    String lastPath() {
        return lastPath;
    }

    String lastBody() {
        return lastBody;
    }

    String lastSignature() {
        return lastSignature;
    }

    void stop() {
        server.stop(0);
    }
}
