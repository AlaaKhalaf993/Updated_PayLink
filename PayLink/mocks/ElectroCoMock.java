import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.Executors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * ElectroCo v2 stand-in: JSON over HTTP, amounts in piasters, every request
 * must carry X-Signature (HMAC-SHA256 of the body, lowercase hex).
 * M-1 owes 18050 piasters. Any other meter is NOT_FOUND, except M-HANG which
 * never answers in time. A payment above the bill is REJECTED.
 */
public class ElectroCoMock {

    private static final Map<String, Long> BILLS = Map.of("M-1", 18050L, "M-2", 4000L);

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8082"));
        String secret = System.getenv().getOrDefault("ELECTROCO_SECRET", "dev-secret");
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/v2/inquiry", ex -> handle(ex, secret, false));
        server.createContext("/v2/payments", ex -> handle(ex, secret, true));
        server.start();
        System.out.println("ElectroCo v2 mock listening on " + port);
    }

    private static void handle(HttpExchange ex, String secret, boolean pay)
            throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String signature = ex.getRequestHeaders().getFirst("X-Signature");
        if (signature == null || !signature.equals(sign(secret, body))) {
            reply(ex, 401, "{\"result\":\"BAD_SIGNATURE\"}");
            return;
        }
        String meter = stringField(body, "meter");
        if ("M-HANG".equals(meter)) {
            sleep(15000);
        }
        Long bill = BILLS.get(meter);
        String json;
        if (bill == null) {
            json = "{\"result\":\"NOT_FOUND\"}";
        } else if (pay) {
            long asked = numberField(body, "amountPiasters");
            json = asked > bill ? "{\"result\":\"REJECTED\"}" : "{\"result\":\"PAID\"}";
        } else {
            json = "{\"result\":\"OK\",\"amountPiasters\":" + bill + "}";
        }
        reply(ex, 200, json);
    }

    private static void reply(HttpExchange ex, int status, String json) throws IOException {
        byte[] out = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, out.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(out);
        }
    }

    private static String sign(String secret, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String stringField(String json, String name) {
        String key = "\"" + name + "\":\"";
        int start = json.indexOf(key);
        if (start < 0) {
            return "";
        }
        int from = start + key.length();
        return json.substring(from, json.indexOf('"', from));
    }

    private static long numberField(String json, String name) {
        String key = "\"" + name + "\":";
        int start = json.indexOf(key);
        if (start < 0) {
            return 0;
        }
        int from = start + key.length();
        int end = from;
        while (end < json.length() && Character.isDigit(json.charAt(end))) {
            end++;
        }
        return Long.parseLong(json.substring(from, end));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
