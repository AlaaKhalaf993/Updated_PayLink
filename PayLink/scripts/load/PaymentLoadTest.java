import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

public class PaymentLoadTest {

  private static final int FIRST_ACCOUNT = 900001;

  public static void main(String[] args) throws Exception {
    String baseUrl = args.length > 0 ? args[0] : "http://localhost:8081";
    int rps = args.length > 1 ? Integer.parseInt(args[1]) : 100;
    int seconds = args.length > 2 ? Integer.parseInt(args[2]) : 60;
    int accounts = args.length > 3 ? Integer.parseInt(args[3]) : 1200;

    int total = rps * seconds;

    System.out.printf("Target: %d payments at %d/s for %ds over %d accounts%n",
        total, rps, seconds, accounts);

    HttpClient http = HttpClient.newBuilder()
        .executor(Executors.newVirtualThreadPerTaskExecutor())
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    Map<String, AtomicInteger> outcomes = new ConcurrentHashMap<>();
    long[] latencies = new long[total];
    AtomicInteger failures = new AtomicInteger();

    ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
    Semaphore inFlight = new Semaphore(500);

    long start = System.nanoTime();
    List<Future<?>> tasks = new ArrayList<>(total);

    for (int i = 0; i < total; i++) {
      long due = start + (long) i * 1_000_000_000L / rps;
      long wait = due - System.nanoTime();
      if (wait > 0) {
        Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
      }
      inFlight.acquire();
      int index = i;
      // Spread requests across all seeded wallets instead of bursting 30 locks onto one wallet.
      String accountId = accountFor(index, accounts);
      String body = "{\"accountId\":\"" + accountId + "\",\"billerCode\":\"ELECTROCO\","
          + "\"serviceCode\":\"ELECTRICITY\",\"billerAccountRef\":\"M-1\","
          + "\"amount\":10.00}";
      HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/payments"))
          .header("Content-Type", "application/json")
          .header("Idempotency-Key", "load-" + index)
          .timeout(Duration.ofSeconds(30))
          .POST(HttpRequest.BodyPublishers.ofString(body))
          .build();
      tasks.add(pool.submit(() -> {
        long began = System.nanoTime();
        String outcome;
        try {
          HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
          outcome = response.statusCode() + " " + statusOf(response.body());
          if (response.statusCode() != 200) {
            failures.incrementAndGet();
          }
        } catch (Exception e) {
          outcome = "ERROR " + e.getClass().getSimpleName();
          failures.incrementAndGet();
        } finally {
          latencies[index] = (System.nanoTime() - began) / 1_000_000L;
          inFlight.release();
        }
        outcomes.computeIfAbsent(outcome, key -> new AtomicInteger()).incrementAndGet();
      }));
    }

    for (Future<?> task : tasks) {
      task.get();
    }
    pool.shutdown();
    double elapsed = (System.nanoTime() - start) / 1_000_000_000.0;

    Arrays.sort(latencies);
    System.out.println();
    System.out.println("Outcomes");
    outcomes.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .forEach(entry -> System.out.printf("  %-24s %d%n", entry.getKey(),
            entry.getValue().get()));
    System.out.println();
    System.out.printf("Elapsed        %.2f s%n", elapsed);
    System.out.printf("Throughput     %.1f payments/s%n", total / elapsed);
    System.out.printf("Latency p50    %d ms%n", percentile(latencies, 50));
    System.out.printf("Latency p95    %d ms%n", percentile(latencies, 95));
    System.out.printf("Latency p99    %d ms%n", percentile(latencies, 99));
    System.out.printf("Errors         %d%n", failures.get());

    int completed = outcomes.getOrDefault("200 COMPLETED", new AtomicInteger()).get();
    boolean ok = completed >= total * 0.95 && total / elapsed >= rps * 0.95;
    System.out.println();
    System.out.println(ok ? "PASS: NFR-02 target met" : "FAIL: NFR-02 target not met");
    System.exit(ok ? 0 : 1);
  }

  private static String accountFor(int index, int accounts) {
    int n = FIRST_ACCOUNT + (index % accounts);
    return String.format("0000aaaa-0000-0000-0000-%012d", n);
  }

  private static String statusOf(String body) {
    int at = body.indexOf("\"status\":\"");
    if (at < 0) {
      return "NO_STATUS";
    }
    int from = at + 10;
    int to = body.indexOf('"', from);
    return to < 0 ? "NO_STATUS" : body.substring(from, to);
  }

  private static long percentile(long[] sorted, int percentile) {
    if (sorted.length == 0) {
      return 0;
    }
    int at = (int) Math.min(sorted.length - 1L, Math.round(sorted.length * percentile / 100.0));
    return sorted[Math.max(0, at - 1)];
  }
}
