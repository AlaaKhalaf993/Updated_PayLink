package com.paylink.payments;

import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerAdapters;
import com.paylink.billers.BillerCallbackListener;
import com.paylink.billers.BillerOutcome;
import com.paylink.billers.BillerPayment;
import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/** Runs a payment from the request to the biller's answer. */
public class PaymentService implements BillerCallbackListener {

  private static final System.Logger LOG = System.getLogger(PaymentService.class.getName());

  private final IdempotencyService idempotency;
  private final PaymentRepository payments;
  private final ServiceRulesPort serviceRules;
  private final FeePort fees;
  private final FraudPort fraud;
  private final AgentValidationPort agents;
  private final WalletPort wallet;
  private final BillerAdapters billers;
  private final PaymentEventPublisher events;
  private final Clock clock;

  /** Creates the service. */
  public PaymentService(
          IdempotencyService idempotency,
          PaymentRepository payments,
          ServiceRulesPort serviceRules,
          FeePort fees,
          FraudPort fraud,
          AgentValidationPort agents,
          WalletPort wallet,
          BillerAdapters billers,
          PaymentEventPublisher events,
          Clock clock) {
    this.idempotency = idempotency;
    this.payments = payments;
    this.serviceRules = serviceRules;
    this.fees = fees;
    this.fraud = fraud;
    this.agents = agents;
    this.wallet = wallet;
    this.billers = billers;
    this.events = events;
    this.clock = clock;
  }

  /** Pays once per (account, idempotency key). */
  public Payment pay(PayCommand command) {
    if (command.agentAccountId() != null && !agents.isAgent(command.agentAccountId())) {
      throw new IllegalArgumentException("Agent account does not exist or is not an agent");
    }
    String requestHash = sha256(String.join("|",
            String.valueOf(command.billerId()),
            String.valueOf(command.serviceId()),
            command.billerAccountRef(),
            command.amount().amount().toPlainString(),
            String.valueOf(command.agentAccountId())));
    String paymentId = idempotency.execute(command.accountId(), command.idempotencyKey(),
            requestHash, () -> process(command).toString());
    return payments.findById(UUID.fromString(paymentId)).orElseThrow();
  }

  /** Settles a payment the biller never answered, from the settlement file or a re-query. */
  public void resolveUnknown(UUID paymentId, boolean settled) {
    Payment payment = payments.findById(paymentId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown payment " + paymentId));
    if (payment.status() != PaymentStatus.UNKNOWN) {
      return;
    }
    settle(payment, settled ? BillerOutcome.CONFIRMED : BillerOutcome.REFUSED);
  }

  private static String sha256(String text) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
              .digest(text.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private UUID process(PayCommand command) {
    BillerAdapter biller = billers.forBiller(command.billerId());
    Payment payment = store(newPayment(command));

    Optional<String> refusal = refusalFor(command);
    if (refusal.isPresent()) {
      reject(payment, refusal.get());
      return payment.id();
    }

    Optional<Payment> reserved = reserveFunds(payment, command);
    if (reserved.isEmpty()) {
      reject(payment, "Insufficient balance");
      return payment.id();
    }

    settleSafely(reserved.get(), send(biller, request(reserved.get(), command)));
    return reserved.get().id();
  }

  private Payment newPayment(PayCommand command) {
    return new Payment(UUID.randomUUID(), command.accountId(), command.billerId(),
            command.serviceId(), command.billerAccountRef(), command.idempotencyKey(),
            new Reference(UUID.randomUUID().toString()), command.amount(), Money.of("0.00"),
            PaymentStatus.INITIATED, null, command.agentAccountId());
  }

  private Optional<String> refusalFor(PayCommand command) {
    return serviceRules.rejectionReason(command.serviceId(), command.amount())
            .or(() -> fraud.rejectionReason(command.accountId(), command.amount()));
  }

  private Optional<Payment> reserveFunds(Payment payment, PayCommand command) {
    Payment priced = payment.withFee(fees.feeFor(command.serviceId(), command.amount()));
    Money total = priced.amount().add(priced.fee());
    if (!wallet.placeHold(priced.accountId(), priced.id(), total)) {
      return Optional.empty();
    }
    Payment held = store(priced.move(PaymentTrigger.HOLD_PLACED));
    return Optional.of(store(held.move(PaymentTrigger.REQUEST_SENT)));
  }

  private BillerPayment request(Payment payment, PayCommand command) {
    return new BillerPayment(payment.reference(), command.billerId(), command.serviceId(),
            command.billerAccountRef(), command.amount());
  }

  private BillerOutcome send(BillerAdapter biller, BillerPayment request) {
    try {
      return biller.pay(request);
    } catch (RuntimeException e) {
      LOG.log(System.Logger.Level.WARNING, "Biller call failed, outcome unknown", e);
      return BillerOutcome.UNKNOWN;
    }
  }

  /**
   * After the request is sent we must not throw: that would free the idempotency key
   * and a retry could charge the customer twice. The payment keeps its last state.
   */
  private void settleSafely(Payment payment, BillerOutcome outcome) {
    try {
      settle(payment, outcome);
    } catch (RuntimeException e) {
      LOG.log(System.Logger.Level.ERROR, "Could not settle payment " + payment.id(), e);
    }
  }

  private void settle(Payment payment, BillerOutcome outcome) {
    switch (outcome) {
      case CONFIRMED -> {
        wallet.captureHold(payment.id());
        publish(store(payment.move(PaymentTrigger.BILLER_CONFIRMED)));
      }
      case REFUSED -> {
        Payment failed = store(payment.move(PaymentTrigger.BILLER_REFUSED)
                .because("Refused by the biller"));
        wallet.releaseHold(failed.id());
        publish(failed);
        store(failed.move(PaymentTrigger.HOLD_RELEASED));
      }
      case UNKNOWN -> {
        if (payment.status() == PaymentStatus.SENT_TO_BILLER) {
          publish(store(payment.move(PaymentTrigger.TIMEOUT)));
        }
      }
      case PENDING -> {
        // stays SENT_TO_BILLER until the callback arrives
      }
    }
  }

  @Override
  public synchronized void onBillerResult(Reference reference, BillerOutcome outcome) {
    Optional<Payment> found = payments.findByReference(reference);
    boolean open = found.isPresent()
            && (found.get().status() == PaymentStatus.SENT_TO_BILLER
            || found.get().status() == PaymentStatus.UNKNOWN);
    if (!open) {
      LOG.log(System.Logger.Level.INFO, "Ignored biller result for " + reference.value());
      return;
    }
    settle(found.get(), outcome);
  }

  private void reject(Payment payment, String reason) {
    publish(store(payment.move(PaymentTrigger.CHECKS_FAILED).because(reason)));
  }

  private Payment store(Payment payment) {
    payments.save(payment);
    return payment;
  }

  private void publish(Payment payment) {
    events.publish(new PaymentEvent(payment.id(), payment.accountId(), payment.reference(),
            payment.amount(), payment.status().name(), payment.failureReason(), clock.instant()));
  }
}
