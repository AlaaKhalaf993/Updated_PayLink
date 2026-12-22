import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

/**
 * AquaCo stand-in: XML over HTTP, answers after 2 to 4 seconds.
 * ACC-7 owes 350.00 and ACC-8 owes 120.50. Any other account is not found
 * (E101), except ACC-HANG which never answers in time.
 * A payment above the bill is refused with E102.
 */
public class AquaCoMock {

    private static final Map<String, String> BILLS =
            Map.of("ACC-7", "350.00", "ACC-8", "120.50");

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8081"));
        int minDelay = Integer.parseInt(System.getenv().getOrDefault("MIN_DELAY_MS", "2000"));
        int maxDelay = Integer.parseInt(System.getenv().getOrDefault("MAX_DELAY_MS", "4000"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/inquiry", ex -> handle(ex, minDelay, maxDelay, false));
        server.createContext("/pay", ex -> handle(ex, minDelay, maxDelay, true));
        server.start();
        System.out.println("AquaCo mock listening on " + port);
    }

    private static void handle(HttpExchange ex, int min, int max, boolean pay)
            throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String account = text(body, "AccountNumber");
        sleep("ACC-HANG".equals(account) ? 15000
                : ThreadLocalRandom.current().nextInt(min, max + 1));
        String root = pay ? "PayResponse" : "InquiryResponse";
        String bill = BILLS.get(account);
        String inner;
        if (bill == null) {
            inner = "<ResultCode>E101</ResultCode>";
        } else if (pay && new java.math.BigDecimal(text(body, "Amount"))
                .compareTo(new java.math.BigDecimal(bill)) > 0) {
            inner = "<ResultCode>E102</ResultCode>";
        } else if (pay) {
            inner = "<ResultCode>00</ResultCode>";
        } else {
            inner = "<ResultCode>00</ResultCode><AmountDue>" + bill + "</AmountDue>";
        }
        byte[] out = ("<" + root + ">" + inner + "</" + root + ">")
                .getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/xml");
        ex.sendResponseHeaders(200, out.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(out);
        }
    }

    private static String text(String xml, String name) {
        int start = xml.indexOf("<" + name + ">");
        int end = xml.indexOf("</" + name + ">");
        if (start < 0 || end < start) {
            return "0";
        }
        return xml.substring(start + name.length() + 2, end).trim();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
