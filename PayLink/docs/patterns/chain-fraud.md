# Chain of Responsibility — Fraud Checks in PayLink

**Module:** `fraud`  
**Package:** `com.paylink.fraud`  
**Payments boundary:** `com.paylink.payments.FraudPort`  
**Pattern form:** ordered list of handlers; the handlers do not hold references to one another.

## 1. Problem

Before a payment proceeds, PayLink needs to apply independent fraud and payment-limit checks. The first failing check returns a customer-facing rejection reason and stops further checks. Keeping these decisions in one growing method would couple database queries, policy rules, and messages, making individual rules harder to change and test.

The current rules in the `fraud` package are:

| Order | Handler | What it checks | Configuration/data |
| --- | --- | --- | --- |
| 1 | `BlockedAccountRule` | Account is blocked and its block has not expired | `accounts.is_blocked`, `blocked_until` |
| 2 | `SinglePaymentLimitRule` | Payment amount is within the minimum and maximum | `fraud_configuration`; property fallbacks `paylink.fraud.single-min` / `single-max` |
| 3 | `DailyPaymentLimitRule` | Today's total does not exceed the account's verification-level limit | `limit_rules` (`DAILY_BASIC`, `DAILY_VERIFIED`), `accounts`, `payments` |
| 4 | `VelocityRule` | Number of recent payments does not exceed the configured count; excessive velocity blocks the account | `limit_rules` (`VELOCITY_COUNT`, `VELOCITY_WINDOW_SECONDS`, `VELOCITY_BLOCK_MINUTES`), `payments`, `accounts` |

The defaults in the current constructors are 5 EGP minimum, 10,000 EGP maximum, 5,000 EGP daily basic limit, 30,000 EGP daily verified limit, and 5 payments per 60 seconds followed by a 10-minute block. Database configuration takes precedence where the rule reads it; application properties provide fallbacks.

## 2. How the pattern is implemented

`FraudRule` defines `Optional<String> check(UUID accountId, Money amount)`: an empty result means the request passes that rule; a present string is its rejection reason. `FraudChain` implements `FraudPort`, receives the Spring-injected list of rules, copies it with `List.copyOf`, and returns the first rejection. Payments depends on the `FraudPort` interface rather than concrete fraud rules.

The chain is a loop over an ordered list, not linked handler objects. Spring's `@Order` annotations on the four rule components define execution order. That keeps each rule independent, while making order a policy decision that should be reviewed when rules change.

## 3. Code before

The behavior being refactored can be represented by a single method that performs every check in sequence:

```java
if (isBlocked(accountId)) return Optional.of("Account is blocked");
if (amount < minimum || amount > maximum) return Optional.of("Amount is outside the limits");
if (spentToday.add(amount) > dailyLimit) return Optional.of("Daily limit exceeded");
if (paymentsInLastMinute >= 5) return Optional.of("Too many payments, account blocked");
return Optional.empty();
```

Each new rule would require editing this central method, which would accumulate unrelated queries, messages, and branches.

## 4. Core chain code

```java
public interface FraudRule {
    Optional<String> check(UUID accountId, Money amount);
}

@Component
public class FraudChain implements FraudPort {
    private final List<FraudRule> rules;

    public FraudChain(List<FraudRule> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public Optional<String> rejectionReason(UUID accountId, Money amount) {
        for (FraudRule rule : rules) {
            Optional<String> reason = rule.check(accountId, amount);
            if (reason.isPresent()) {
                return reason;
            }
        }
        return Optional.empty();
    }
}
```

## 5. Why this is Chain of Responsibility

A payment request is passed through handlers that share one interface. Each handler makes its own decision: return a reason to stop, or return empty so the next handler can run. `PaymentService` calls the fraud port and does not need to know which rules implement it. A new check can be introduced as another `FraudRule` component without adding its logic to the chain loop.

## 6. Fit with the current repository

The primary implementation is under `src/main/java/com/paylink/fraud/`, with the contract at `fraud/FraudRule.java`, concrete handlers in their correspondingly named classes, and `fraud/FraudChain.java`. `PaymentService` uses `payments/FraudPort.java`.

There is also a legacy fallback implementation: `payments/adapter/ChainFraudPort.java`, constructed by `DemoPortsConfig` under `@ConditionalOnMissingBean(FraudPort.class)`. It contains only blocked-account and daily-limit rules. When the `fraud` package's `FraudChain` bean is active, this fallback is not selected; if the fraud bean is absent, the fallback does not provide the single-payment or velocity checks. This is a maintenance concern because the repository contains two implementations of overlapping policy. The intended complete behavior described here is the four Spring-managed rules in `com.paylink.fraud`.

The daily-limit implementation includes `INITIATED` payments in its sum because `PaymentService` persists the current request before calling fraud checks. This prevents omitting the in-flight payment and avoids adding its amount a second time. The velocity rule likewise counts recent in-flight statuses, then records an account block and audit event when the configured threshold is exceeded.

## 7. Tests and verification references

Relevant tests in the repository are `src/test/java/com/paylink/fraud/FraudChainTest.java` and `FraudRulesIntegrationTest.java`. The first covers chain behavior; the integration tests cover rule behavior against the application setup. The repository README documents `./mvnw verify` as its full verification command.

## 8. Trade-offs and review points

- The first refusal is returned, so the customer receives one reason at a time. This matches the current design but may require a retry after correcting the first issue to discover another.
- Rule ordering affects the message and behavior. The order currently lives in annotations; duplicate or missing order values deserve attention in review.
- The duplicate fallback is a separate risk from the pattern itself. Keeping one authoritative implementation avoids drift in thresholds and user-facing messages.

## 9. Assignment/report note

The original `chain-of-responsibility.md` contains an assignment instruction requiring the student to supply their own pre-change code, prompt-log excerpt, AI answer, and critique. That instruction is retained as a student task rather than treated as a request to fabricate evidence. Add the actual material from `docs/prompt-log.md` and your own critique before submission; the illustrative “Code before” snippet above is explanatory, not a claim that it was copied from a recorded prior version.
