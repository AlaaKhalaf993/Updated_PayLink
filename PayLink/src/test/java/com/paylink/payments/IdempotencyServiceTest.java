package com.paylink.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class IdempotencyServiceTest {

    private static final Duration TTL = Duration.ofHours(24);
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private final IdempotencyStore store = new InMemoryIdempotencyStore();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final IdempotencyService service = new IdempotencyService(store, clock, TTL);
    private final UUID account = UUID.randomUUID();

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void firstRequestRunsTheActionAndReturnsItsResponse() {
        String response = service.execute(account, "key-1", "hash-1", () -> "PAYMENT-1");

        assertThat(response).isEqualTo("PAYMENT-1");
    }

    @Test
    void repeatedRequestReturnsTheStoredResponseWithoutRunningTheActionAgain() {
        AtomicInteger executions = new AtomicInteger();

        String first = service.execute(account, "key-1", "hash-1", () -> {
            executions.incrementAndGet();
            return "PAYMENT-1";
        });
        String second = service.execute(account, "key-1", "hash-1", () -> {
            executions.incrementAndGet();
            return "PAYMENT-2";
        });

        assertThat(first).isEqualTo("PAYMENT-1");
        assertThat(second).isEqualTo("PAYMENT-1");
        assertThat(executions.get()).isEqualTo(1);
    }

    @Test
    void sameKeyWithDifferentDataIsAConflict() {
        service.execute(account, "key-1", "hash-1", () -> "PAYMENT-1");

        assertThatThrownBy(() -> service.execute(account, "key-1", "hash-OTHER", () -> "PAYMENT-2"))
                .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void sameKeyForDifferentAccountsIsIndependent() {
        UUID otherAccount = UUID.randomUUID();

        String first = service.execute(account, "key-1", "hash-1", () -> "PAYMENT-A");
        String second = service.execute(otherAccount, "key-1", "hash-1", () -> "PAYMENT-B");

        assertThat(first).isEqualTo("PAYMENT-A");
        assertThat(second).isEqualTo("PAYMENT-B");
    }

    @Test
    void failedActionDoesNotBlockARetryWithTheSameKey() {
        assertThatThrownBy(() -> service.execute(account, "key-1", "hash-1", () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        String retry = service.execute(account, "key-1", "hash-1", () -> "PAYMENT-1");

        assertThat(retry).isEqualTo("PAYMENT-1");
    }

    @Test
    void expiredKeyIsTreatedAsANewRequest() {
        service.execute(account, "key-1", "hash-1", () -> "OLD");
        Clock later = Clock.fixed(NOW.plus(TTL).plusSeconds(1), ZoneOffset.UTC);
        IdempotencyService laterService = new IdempotencyService(store, later, TTL);

        String response = laterService.execute(account, "key-1", "hash-1", () -> "NEW");

        assertThat(response).isEqualTo("NEW");
    }

    @Test
    void concurrentRequestsWithTheSameKeyRunTheActionOnlyOnce() throws Exception {
        AtomicInteger executions = new AtomicInteger();
        AtomicInteger unexpected = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < 8; i++) {
            futures.add(pool.submit(() -> {
                try {
                    start.await();
                    service.execute(account, "key-race", "hash-1", () -> {
                        executions.incrementAndGet();
                        sleep(200);
                        return "PAYMENT-1";
                    });
                } catch (IdempotencyInProgressException expected) {
                    // the request that lost the race: allowed
                } catch (Exception e) {
                    unexpected.incrementAndGet();
                }
            }));
        }
        start.countDown();
        for (Future<?> future : futures) {
            future.get();
        }
        pool.shutdown();

        assertThat(executions.get()).isEqualTo(1);
        assertThat(unexpected.get()).isZero();
    }
}