package com.paylink.payments;

import com.paylink.billers.BillerAdapters;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Re-queries the payments a biller never answered, at the delays in
 * paylink.payments.retry-delays. After the last delay the payment is left for
 * reconciliation (FR-13).
 */
@Component
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class UnknownPaymentRetryJob {

  private static final Duration TICK = Duration.ofMinutes(1);

  private final JdbcPaymentRepository payments;
  private final BillerAdapters billers;
  private final PaymentService service;
  private final Clock clock;
  private final List<Duration> delays;

  public UnknownPaymentRetryJob(JdbcPaymentRepository payments, BillerAdapters billers,
      PaymentService service, Clock clock,
      @Value("${paylink.payments.retry-delays:PT1M,PT5M,PT15M}") String delays) {
    this.payments = payments;
    this.billers = billers;
    this.service = service;
    this.clock = clock;
    this.delays = Arrays.stream(delays.split(",")).map(String::trim).map(Duration::parse).toList();
  }

  @Scheduled(fixedDelayString = "${paylink.payments.retry-tick-ms:60000}")
  public void retryUnknownPayments() {
    Instant now = clock.instant();
    for (Payment payment : payments.findByStatus(PaymentStatus.UNKNOWN)) {
      boolean due = payments.unknownSince(payment.id())
          .map(since -> isDue(since, now))
          .orElse(false);
      if (due) {
        new RetryCommand(billers.forBiller(payment.billerId()), service).execute(payment);
      }
    }
  }

  boolean isDue(Instant unknownSince, Instant now) {
    Duration elapsed = Duration.between(unknownSince, now);
    return delays.stream().anyMatch(delay -> {
      Duration afterDelay = elapsed.minus(delay);
      return !afterDelay.isNegative() && afterDelay.compareTo(TICK) < 0;
    });
  }

  List<Duration> delays() {
    return delays;
  }
}
