package com.paylink.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IdempotencyServiceBranchesTest {

  private static final Instant NOW = Instant.parse("2026-12-17T20:00:00Z");
  private static final Duration TTL = Duration.ofHours(24);
  private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
  private static final String KEY = "key-1";
  private static final String HASH = "hash-1";

  private final IdempotencyStore store = mock(IdempotencyStore.class);
  private final IdempotencyService service =
      new IdempotencyService(store, Clock.fixed(NOW, ZoneOffset.UTC), TTL);

  @Test
  void runsTheActionAndStoresItsResponseWhenTheKeyIsFree() {
    when(store.reserve(any(), eq(NOW))).thenReturn(true);

    String response = service.execute(ACCOUNT, KEY, HASH, () -> "payment-1");

    assertEquals("payment-1", response);
    verify(store).complete(ACCOUNT, KEY, "payment-1");
    verify(store, never()).release(any(), any());
  }

  @Test
  void releasesTheKeyWhenTheActionFails() {
    when(store.reserve(any(), eq(NOW))).thenReturn(true);

    IllegalStateException failure = assertThrows(IllegalStateException.class,
        () -> service.execute(ACCOUNT, KEY, HASH, () -> {
          throw new IllegalStateException("biller down");
        }));

    assertEquals("biller down", failure.getMessage());
    verify(store).release(ACCOUNT, KEY);
    verify(store, never()).complete(any(), any(), any());
  }

  @Test
  void replaysTheStoredResponseForTheSameRequest() {
    when(store.reserve(any(), eq(NOW))).thenReturn(false);
    when(store.find(ACCOUNT, KEY)).thenReturn(Optional.of(record(HASH, "payment-1")));

    assertEquals("payment-1", service.execute(ACCOUNT, KEY, HASH, () -> "unused"));
  }

  @Test
  void rejectsTheSameKeyWithDifferentData() {
    when(store.reserve(any(), eq(NOW))).thenReturn(false);
    when(store.find(ACCOUNT, KEY)).thenReturn(Optional.of(record("other-hash", "payment-1")));

    assertThrows(IdempotencyConflictException.class,
        () -> service.execute(ACCOUNT, KEY, HASH, () -> "unused"));
  }

  @Test
  void reportsTheRequestAsInProgressWhileTheFirstOneIsStillRunning() {
    when(store.reserve(any(), eq(NOW))).thenReturn(false);
    when(store.find(ACCOUNT, KEY)).thenReturn(Optional.of(record(HASH, null)));

    assertThrows(IdempotencyInProgressException.class,
        () -> service.execute(ACCOUNT, KEY, HASH, () -> "unused"));
  }

  @Test
  void reportsTheRequestAsInProgressWhenTheRecordDisappeared() {
    when(store.reserve(any(), eq(NOW))).thenReturn(false);
    when(store.find(ACCOUNT, KEY)).thenReturn(Optional.empty());

    assertThrows(IdempotencyInProgressException.class,
        () -> service.execute(ACCOUNT, KEY, HASH, () -> "unused"));
  }

  private static IdempotencyRecord record(String hash, String response) {
    return new IdempotencyRecord(ACCOUNT, KEY, hash, response, NOW.plus(TTL));
  }
}
