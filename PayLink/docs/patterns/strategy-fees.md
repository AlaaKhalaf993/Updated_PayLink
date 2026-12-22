# Strategy — Fee Calculation in PayLink

**Module:** `fees`  
**Package:** `com.paylink.fees`  
**Payments boundary:** `com.paylink.payments.FeePort`

## 1. Problem

PayLink charges different fees depending on the biller and service. The current defaults are:

- Electricity and water: fixed 2.50 EGP.
- Mobile top-up: 1.5% of the payment, with a 1.00 EGP minimum.
- Internet: 2.00 EGP for amounts up to and including 200.00 EGP, then 4.00 EGP above that threshold.

A promotion can override the calculated fee for a biller. Active fee rules and promotions are stored in the database, so the payment flow should not need to change when fee values or shapes change.

## 2. Code before

The earlier approach can be represented as one method choosing a formula with a switch:

```java
BigDecimal fee;
switch (type) {
  case "FIXED" -> fee = fixed;
  case "PERCENTAGE" -> fee = amount.multiply(percentage).divide(HUNDRED, 2, HALF_UP)
      .max(minFee);
  case "TIERED" -> fee = amount.compareTo(threshold) <= 0 ? below : above;
  default -> fee = BigDecimal.ZERO;
}
return fee.setScale(2, RoundingMode.HALF_UP);
```

This puts every formula and rounding decision in one method. It also risks treating an unsupported type as a zero fee, hiding bad configuration.

## 3. Strategy design in the repository

`FeeStrategy` defines `BigDecimal calculate(BigDecimal paymentAmount)`. Each fee formula has its own implementation:

| Strategy | Calculation |
| --- | --- |
| `FixedFeeStrategy` | Return the configured fixed amount. |
| `PercentageFeeStrategy` | Calculate amount × percentage / 100, rounded to two decimals with `HALF_UP`, then apply the configured minimum. |
| `TieredFeeStrategy` | Use the lower fee at or below the threshold and the upper fee above it. |

`FeeCalculationAdapter` implements `payments.FeePort`. It looks up the active service and its biller, checks for a currently active promotion, then reads the newest active `fee_rules` row. A promotion's `fee_override` takes precedence. If no fee rule exists, the adapter uses the documented default for the biller's category. It maps the selected row to a strategy and returns the calculated amount as `Money`.

Unknown fee types and unsupported categories throw `IllegalArgumentException`; they do not silently become a zero fee. Constructors validate strategy parameters. Fixed and tiered fees use `RoundingMode.UNNECESSARY` when setting two decimal places, so a configured amount such as 2.505 fails rather than being rounded without an explicit policy. Percentage fees use `HALF_UP`.

## 4. Core strategy interface and example

```java
public interface FeeStrategy {
    BigDecimal calculate(BigDecimal paymentAmount);
}

public class PercentageFeeStrategy implements FeeStrategy {
    private final BigDecimal percentage;
    private final BigDecimal minimumFee;

    @Override
    public BigDecimal calculate(BigDecimal paymentAmount) {
        if (paymentAmount == null || paymentAmount.signum() < 0) {
            throw new IllegalArgumentException("paymentAmount must be non-negative");
        }
        BigDecimal percentageFee = paymentAmount.multiply(percentage)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return percentageFee.max(minimumFee).setScale(2, RoundingMode.HALF_UP);
    }
}
```

The adapter selects the implementation based on the fee rule:

```java
private static FeeStrategy strategy(FeeRule rule) {
    return switch (rule.type()) {
        case "FIXED" -> new FixedFeeStrategy(rule.fixed());
        case "PERCENTAGE" -> new PercentageFeeStrategy(rule.percentage(), rule.minimum());
        case "TIERED" -> new TieredFeeStrategy(rule.threshold(), rule.below(), rule.above());
        default -> throw new IllegalArgumentException(
                "Unsupported fee rule type " + rule.type());
    };
}
```

## 5. Why this is Strategy

The adapter is the context: it chooses a `FeeStrategy` from the database rule and delegates the calculation. Each strategy encapsulates one calculation and its validation/rounding behavior. Adding another fee formula can be done by adding an implementation and extending the mapping, without placing all formulas in the payment flow.

## 6. Repository map and configuration

| Pattern part | File |
| --- | --- |
| Strategy interface | `src/main/java/com/paylink/fees/FeeStrategy.java` |
| Concrete strategies | `FixedFeeStrategy.java`, `PercentageFeeStrategy.java`, `TieredFeeStrategy.java` in `com/paylink/fees` |
| Context and `FeePort` adapter | `src/main/java/com/paylink/fees/FeeCalculationAdapter.java` |
| Fee administration | `FeeConfigurationService.java`, `fees/web/FeeConfigurationController.java` |
| Payments-facing port | `src/main/java/com/paylink/payments/FeePort.java` |

`fee_rules` and `promotions` supply database-backed values. `FeeConfigurationController` and its service support administration. The seeded defaults and schema should be checked in migration `V5` when documenting exact deployment data.

## 7. Duplication critique, checked against the current checkout

`strategy-fees.md` says the payments-side `JdbcFeePort` and its bean were deleted, but the current local repository still contains `src/main/java/com/paylink/payments/adapter/JdbcFeePort.java`. The class is not referenced by `DemoPortsConfig` in the checked-out source, and the configured fee bean is `FeeCalculationAdapter` (`@Component`). Thus the source currently has a leftover alternate implementation class, but no second fee bean registered by that configuration. Keeping the unused class can still confuse maintainers; confirm it has no external references before removing it. The earlier claim that it was deleted does not match this checkout.

## 8. Trade-offs and tests

There is one implementation class per formula, and the adapter's database-row-to-strategy mapping must be updated when a new fee type is introduced. The database fallback when no rule exists is intentional; an unknown fee type is a configuration error and should fail explicitly.

The repository's relevant tests are `FeeStrategiesTest`, `FeeCalculationAdapterTest`, and `FeePromotionIntegrationTest` under `src/test/java/com/paylink/fees/`. The README documents `./mvnw verify` as the full verification command.

## 9. Assignment/report note

The source documents ask the student to include the real pre-change code, the AI refactoring prompt and response from `docs/prompt-log.md`, and a personal critique. Those are assignment requirements, not facts to invent. The “Code before” section above is an illustrative reconstruction; replace or confirm it with the actual earlier code and prompt-log evidence before submission.
