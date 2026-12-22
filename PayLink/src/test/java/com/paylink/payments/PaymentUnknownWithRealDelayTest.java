package com.paylink.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billers.BillerAdapters;
import com.paylink.billers.electroco.ElectroCoAdapter;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Hard case 2 end to end inside the payments module: a real ElectroCoAdapter
 * talks to a server that answers after 12 seconds, with the production 10
 * second timeout. The payment must end UNKNOWN and the wallet hold must stay.
 */
class PaymentUnknownWithRealDelayTest {

  private final Map<UUID, Payment> saved = new LinkedHashMap<>();
  private final List<PaymentEvent> events = new ArrayList<>();
  private final WalletPort wallet = mock(WalletPort.class);
  private final FeePort fees = mock(FeePort.class);
  private final FraudPort fraud = mock(FraudPort.class);
  private final AgentValidationPort agents = mock(AgentValidationPort.class);
  private final ServiceRulesPort rules = mock(ServiceRulesPort.class);
  private final BillerId electroCo = new BillerId("ELECTROCO");
  private final UUID account = UUID.randomUUID();
  private HttpServer server;
  private PaymentService service;

  private final PaymentRepository repository = new PaymentRepository() {
    @Override
    public void save(Payment payment) {
      saved.put(payment.id(), payment);
    }

    @Override
    public Optional<Payment> findById(UUID id) {
      return Optional.ofNullable(saved.get(id));
    }

    @Override
    public Optional<Payment> findByReference(Reference reference) {
      return saved.values().stream()
          .filter(p -> p.reference().equals(reference))
          .findFirst();
    }
  };

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(
        new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/", exchange -> {
      try {
        Thread.sleep(12_000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      exchange.close();
    });
    server.start();

    Clock clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC);
    IdempotencyService idempotency = new IdempotencyService(
        new InMemoryIdempotencyStore(), clock, Duration.ofHours(24));
    when(fees.feeFor(any(), any())).thenReturn(Money.of("5.00"));
    when(fraud.rejectionReason(any(), any())).thenReturn(Optional.empty());
    when(rules.rejectionReason(any(), any())).thenReturn(Optional.empty());
    when(wallet.placeHold(any(), any(), any())).thenReturn(true);
    ElectroCoAdapter adapter = new ElectroCoAdapter(
        "http://127.0.0.1:" + server.getAddress().getPort(),
        Duration.ofSeconds(10), "test-secret");
    service = new PaymentService(idempotency, repository, rules, fees, fraud,
        agents, wallet, new BillerAdapters(Map.of(electroCo, adapter)), events::add, clock);
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void aBillerAnsweringAfterTwelveSecondsLeavesTheMoneyHeld() {
    PayCommand command = new PayCommand(account, electroCo, new ServiceId("ELECTRICITY"),
        "M-1", Money.of("100.00"), "key-hc2");

    long start = System.nanoTime();
    Payment payment = service.pay(command);
    Duration waited = Duration.ofNanos(System.nanoTime() - start);

    assertThat(payment.status()).isEqualTo(PaymentStatus.UNKNOWN);
    assertThat(waited).isBetween(Duration.ofSeconds(9), Duration.ofSeconds(12));
    verify(wallet).placeHold(account, payment.id(), Money.of("105.00"));
    verify(wallet, never()).releaseHold(any());
    verify(wallet, never()).captureHold(any());
  }
}