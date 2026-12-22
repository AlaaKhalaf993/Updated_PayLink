# Command: retry the payments a biller never answered

Where: com.paylink.payments (RetryCommand, UnknownPaymentRetryJob), with BillerAdapter.status in
com.paylink.billers.
Owner: Abdelrahman (Person 2). The job decides when; the command decides what to do with the answer.

## The problem

FR-13 covers the payment the biller never answered. The money is held, the biller may or may not
have received the instruction, and the payment sits in UNKNOWN. The brief asks to ask again one,
five and fifteen minutes after it became UNKNOWN, and after the last delay to leave it for
reconciliation.

That sentence holds three decisions that are not the same decision:

- when to look (a schedule),
- how long the payment is still worth asking about (a policy),
- what to do with one payment's answer (an operation).

Kept in one method, the operation cannot be tested without a scheduler and a clock, and the
policy cannot be tested at all without waiting.

## Code before

The first working version is one scheduled method that does all three:

@Scheduled(fixedDelay = 60_000)
public void retryUnknown() {
    for (Payment payment : repository.findByStatus(PaymentStatus.UNKNOWN)) {
        if (Duration.between(payment.updatedAt(), Instant.now()).toMinutes() < 1) {
            continue;
        }
        BillerOutcome answer = billers.forBiller(payment.billerId()).pay(again(payment));
        if (answer == BillerOutcome.CONFIRMED) {
            service.resolveUnknown(payment.id(), true);
        }
    }
}

It passes a happy-path test and hides two problems. The retry is a second send, and the timing
check is a single threshold that would ask again on every tick after the first minute.

## What was produced, and the critique

The retry work was built with AI assistance and is logged in docs/prompt-log.md, Entry 18.

The first critique is the one that changed the design: a retry must not re-send. The biller
mocks do not remember a reference, so a second pay() is not a repeat of the first, it is a new
instruction, and a biller that did receive the first one can charge the customer twice. The port
therefore gained a read-back, with a default that says "this biller cannot be asked":

default Optional<BillerOutcome> status(Reference reference) {
    return Optional.empty();
}

An empty answer is a real answer. The payment is left UNKNOWN for reconciliation instead of being
guessed at, which is the difference between a slow payment and a double charge.

The second critique is about what the command owns. RetryCommand holds no clock and no
repository: it receives one Payment, asks the biller, and reports whether the biller answered. The
window belongs to the job. That is what makes RetryCommandTest two mocks and no Spring context,
with three cases: the biller confirms, the biller refuses, and the biller cannot be asked.

The third is the window itself, which is a decision and not an if. A one-minute job that compares
elapsed time against each configured delay asks again on every tick after the first minute. The
job therefore accepts a one-minute band after each delay, so a payment is retried once per delay:

boolean isDue(Instant unknownSince, Instant now) {
    Duration elapsed = Duration.between(unknownSince, now);
    return delays.stream().anyMatch(delay -> {
        Duration afterDelay = elapsed.minus(delay);
        return !afterDelay.isNegative() && afterDelay.compareTo(TICK) < 0;
    });
}

The delays are configuration, not constants: paylink.payments.retry-delays defaults to
PT1M,PT5M,PT15M and the job parses it at construction.

The fourth is the bean condition. @EnableScheduling sits on PaymentConfig, behind
paylink.payments.enabled. The job repeats the same condition, because without it the bean exists
in the context where payments is off and PaylinkApplicationTests.contextLoads fails with an
UnsatisfiedDependencyException. That is the failure PR #73 hit, and the reason the condition is
written twice on purpose.

## Final code

public class RetryCommand {

  private final BillerAdapter biller;
  private final PaymentService payments;

  public RetryCommand(BillerAdapter biller, PaymentService payments) {
    this.biller = biller;
    this.payments = payments;
  }

  public boolean execute(Payment payment) {
    Optional<BillerOutcome> answer = biller.status(payment.reference());
    if (answer.isEmpty()) {
      return false;
    }
    payments.resolveUnknown(payment.id(), answer.get() == BillerOutcome.CONFIRMED);
    return true;
  }
}

The invoker builds one command per payment and ignores the result when it has nothing to do with it:

for (Payment payment : payments.findByStatus(PaymentStatus.UNKNOWN)) {
    boolean due = payments.unknownSince(payment.id()).map(since -> isDue(since, now)).orElse(false);
    if (due) {
        new RetryCommand(billers.forBiller(payment.billerId()), service).execute(payment);
    }
}

## Why this is Command

The request itself is the object: one execute(), two collaborators, and a boolean answer. The
invoker knows nothing about billers, references or payment statuses; it only knows that a payment
looks due. That boundary is also what makes the class diagram's Command (retry) entry honest, and
what lets a second invoker (a support action, or a reconciliation step) issue the same request
without copying the logic.

## What it costs

The command returns only true or false, so the invoker cannot tell "the biller says it failed"
from "the biller could not be asked". That is deliberate, because both leave the retry list, but
only the first settles the payment and the second is for reconciliation. A caller that needs the
difference has to read the payment back.

The command also holds the Payment entity rather than an id, which ties it to the persistence
model. A queue or an outbox would want a version that carries the id only, and the current shape
is the reason the retry cannot be handed to a worker yet.
