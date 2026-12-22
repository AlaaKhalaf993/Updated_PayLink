package com.paylink.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerAdapters;
import com.paylink.billers.BillerOutcome;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {

  private final Map<UUID, Payment> saved = new LinkedHashMap<>();
  private final List<PaymentEvent> events = new ArrayList<>();
  private final WalletPort wallet = mock(WalletPort.class);
  private final FeePort fees = mock(FeePort.class);
  private final FraudPort fraud = mock(FraudPort.class);
  private final AgentValidationPort agents = mock(AgentValidationPort.class);
  private final ServiceRulesPort rules = mock(ServiceRulesPort.class);
  private final BillerAdapter biller = mock(BillerAdapter.class);
  private final BillerId billerId = mock(BillerId.class);
  private final ServiceId serviceId = mock(ServiceId.class);
  private final UUID account = UUID.randomUUID();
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
  void setUp() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);
    IdempotencyService idempotency = new IdempotencyService(
        new InMemoryIdempotencyStore(), clock, Duration.ofHours(24));
    when(fees.feeFor(any(), any())).thenReturn(Money.of("5.00"));
    when(fraud.rejectionReason(any(), any())).thenReturn(Optional.empty());
    when(rules.rejectionReason(any(), any())).thenReturn(Optional.empty());
    when(wallet.placeHold(any(), any(), any())).thenReturn(true);
    service = new PaymentService(idempotency, repository, rules, fees, fraud,
        agents, wallet, new BillerAdapters(Map.of(billerId, biller)), events::add, clock);
  }

  private PayCommand command(String key) {
    return new PayCommand(account, billerId, serviceId, "METER-1", Money.of("100.00"), key);
  }

  private PayCommand command(String key, UUID agentId) {
    return new PayCommand(account, billerId, serviceId, "METER-1", Money.of("100.00"), key,
        agentId);
  }

  private Payment payWith(BillerOutcome outcome) {
    when(biller.pay(any())).thenReturn(outcome);
    return service.pay(command("key-1"));
  }

  @Test
  void confirmedPaymentHoldsAmountPlusFeeThenCapturesIt() {
    Payment payment = payWith(BillerOutcome.CONFIRMED);

    assertThat(payment.status()).isEqualTo(PaymentStatus.COMPLETED);
    verify(wallet).placeHold(account, payment.id(), Money.of("105.00"));
    verify(wallet).captureHold(payment.id());
  }

  @Test
  void refusedPaymentReleasesTheHoldAndReportsTheReason() {
    Payment payment = payWith(BillerOutcome.REFUSED);

    assertThat(payment.status()).isEqualTo(PaymentStatus.REFUNDED);
    verify(wallet).releaseHold(payment.id());
    assertThat(events).anyMatch(e -> e.isFailure() && e.failureReason() != null);
  }

  @Test
  void timeoutLeavesTheMoneyHeld() {
    Payment payment = payWith(BillerOutcome.UNKNOWN);

    assertThat(payment.status()).isEqualTo(PaymentStatus.UNKNOWN);
    verify(wallet, never()).releaseHold(any());
    verify(wallet, never()).captureHold(any());
  }

  @Test
  void duplicateCallbackIsAppliedOnce() {
    Payment pending = payWith(BillerOutcome.PENDING);

    service.onBillerResult(pending.reference(), BillerOutcome.CONFIRMED);
    service.onBillerResult(pending.reference(), BillerOutcome.CONFIRMED);

    assertThat(saved.get(pending.id()).status()).isEqualTo(PaymentStatus.COMPLETED);
    verify(wallet, times(1)).captureHold(pending.id());
  }

  @Test
  void insufficientBalanceIsRejectedWithoutCallingTheBiller() {
    when(wallet.placeHold(any(), any(), any())).thenReturn(false);

    Payment payment = service.pay(command("key-1"));

    assertThat(payment.status()).isEqualTo(PaymentStatus.REJECTED);
    verify(biller, never()).pay(any());
  }

  @Test
  void fraudRuleRejectsBeforeAnyMoneyIsHeld() {
    when(fraud.rejectionReason(any(), any())).thenReturn(Optional.of("Daily limit exceeded"));

    Payment payment = service.pay(command("key-1"));

    assertThat(payment.status()).isEqualTo(PaymentStatus.REJECTED);
    assertThat(payment.failureReason()).isEqualTo("Daily limit exceeded");
    verify(wallet, never()).placeHold(any(), any(), any());
  }

  @Test
  void sameRequestTwiceMakesOnePayment() {
    Payment first = payWith(BillerOutcome.CONFIRMED);
    Payment second = service.pay(command("key-1"));

    assertThat(second.id()).isEqualTo(first.id());
    verify(biller, times(1)).pay(any());
  }

  @Test
  void persistsValidatedAgentAttributionWithThePayment() {
    UUID agentId = UUID.randomUUID();
    when(agents.isAgent(agentId)).thenReturn(true);
    when(biller.pay(any())).thenReturn(BillerOutcome.CONFIRMED);

    Payment payment = service.pay(command("agent-key", agentId));

    assertThat(payment.agentAccountId()).isEqualTo(agentId);
    assertThat(payment.status()).isEqualTo(PaymentStatus.COMPLETED);
  }

  @Test
  void rejectsUnknownOrNonAgentAttributionBeforeCreatingAPayment() {
    UUID customerId = UUID.randomUUID();
    when(agents.isAgent(customerId)).thenReturn(false);

    assertThatThrownBy(() -> service.pay(command("bad-agent-key", customerId)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("not an agent");

    assertThat(saved).isEmpty();
    verify(biller, never()).pay(any());
  }

  @Test
  void idempotencyTreatsDifferentAgentAttributionAsDifferentRequestData() {
    UUID firstAgent = UUID.randomUUID();
    UUID secondAgent = UUID.randomUUID();
    when(agents.isAgent(firstAgent)).thenReturn(true);
    when(agents.isAgent(secondAgent)).thenReturn(true);
    when(biller.pay(any())).thenReturn(BillerOutcome.CONFIRMED);

    service.pay(command("agent-idempotency-key", firstAgent));

    assertThatThrownBy(() -> service.pay(command("agent-idempotency-key", secondAgent)))
        .isInstanceOf(IdempotencyConflictException.class);
    verify(biller).pay(any());
  }

  @Test
  void errorAfterSendingNeverAllowsASecondCharge() {
    org.mockito.Mockito.doThrow(new IllegalStateException("database down"))
        .when(wallet).captureHold(any());

    Payment first = payWith(BillerOutcome.CONFIRMED);
    Payment retry = service.pay(command("key-1"));

    assertThat(retry.id()).isEqualTo(first.id());
    verify(biller, times(1)).pay(any());
  }
}
