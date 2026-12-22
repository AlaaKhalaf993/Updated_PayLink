import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

/**
 * TopUpNet stand-in: answers ACCEPTED at once and sends the final result
 * later as a callback to CALLBACK_URL.
 * 01012345678 ends SUCCESS, 01099999999 ends FAILED, 01011111111 sends the
 * SUCCESS callback twice (hard case 6), 01000000000 never sends a callback.
 * Any other number is REJECTED.
 */
public class TopUpNetMock {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8083"));
        String callbackUrl = System.getenv().getOrDefault(
                "CALLBACK_URL", "http://localhost:8080/callbacks/topupnet");
        long delay = Long.parseLong(System.getenv().getOrDefault("CALLBACK_DELAY_MS", "3000"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/topup", ex -> handle(ex, callbackUrl, delay));
        server.start();
        System.out.println("TopUpNet mock listening on " + port
                + ", callbacks go to " + callbackUrl);
    }

    private static void handle(HttpExchange ex, String callbackUrl, long delay)
            throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String phone = field(body, "phone");
        String reference = field(body, "reference");
        String finalStatus = switch (phone) {
            case "01012345678", "01011111111" -> "SUCCESS";
            case "01099999999" -> "FAILED";
            default -> null;
        };
        boolean accepted = finalStatus != null || "01000000000".equals(phone);
        reply(ex, accepted ? "{\"status\":\"ACCEPTED\"}" : "{\"status\":\"REJECTED\"}");
        if (finalStatus != null) {
            int times = "01011111111".equals(phone) ? 2 : 1;
            sendCallbackLater(callbackUrl, reference, finalStatus, delay, times);
        }
    }

    private static void sendCallbackLater(String url, String reference, String status,
            long delay, int times) {
        new Thread(() ->  {
            try {
                Thread.sleep(delay);
                String json = "{\"reference\":\"" + reference + "\",\"status\":\""
                        + status + "\"}";
                for (int i = 0; i < times; i++) {
                    HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(json))
                            .build();
                    HttpResponse<String> response =
                            HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                    System.out.println("callback " + json + " -> " + response.statusCode());
                }
            } catch (IOException e) {
                System.out.println("callback failed: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
        
    }

    private static void reply(HttpExchange ex, String json) throws IOException {
        byte[] out = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, out.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(out);
        }
    }

    private static String field(String json, String name) {
        String key = "\"" + name + "\":\"";
        int start = json.indexOf(key);
        if (start < 0) {
            return "";
        }
        int from = start + key.length();
        return json.substring(from, json.indexOf('"', from));
    }
}
