# Pattern note: State (payment life cycle)

**Owner:** Abdelrahman (Person 2)  **Module:** `payments`  **Folder:** `src/main/java/com/paylink/payments/`

## 1. Problem
A payment is in exactly one of 8 states and only 9 transitions are allowed
(brief section 2.5). A wrong transition can double-charge or refund money that
the biller already received (for example `UNKNOWN` must never be refunded
directly). The rules must be in one place and easy to test.

## 2. Code before (first working version, TDD green step)
Commit `4bc77b4`. One `switch` with repeated `if` blocks:

```java
switch (current) {
  case INITIATED:
    if (trigger == PaymentTrigger.HOLD_PLACED) { return PaymentStatus.FUNDS_HELD; }
    if (trigger == PaymentTrigger.CHECKS_FAILED) { return PaymentStatus.REJECTED; }
    break;
  case SENT_TO_BILLER:
    if (trigger == PaymentTrigger.BILLER_CONFIRMED) { return PaymentStatus.COMPLETED; }
    // ... more ifs for every state
}
throw new IllegalPaymentTransitionException(current, trigger);
```
Problems: all states in one method, every new state or trigger edits the same
method, and the final states are only the missing cases.

## 3. AI refactoring prompt and answer
**Prompt:** <<paste the exact prompt you sent>>

**Answer (summary):** a `PaymentState` interface and one class per state, each
class returning the next state for a trigger or throwing
`IllegalPaymentTransitionException`.

## 4. My critique of the answer
- **Naming clash.** The design calls the input `event`, but `PaymentEvent` is
  already the message published to the broker. I renamed the input to
  `PaymentTrigger`.
- **Eight classes were unnecessary.** The states have no data, only behaviour of
  two or three lines. I used one `enum` (`PaymentStates`) with a body per
  constant. This keeps the State pattern and avoids eight nearly empty files.
  Deviation from the class diagram, to update there.
- **Fragile lookup.** `PaymentStates.of(status)` uses `valueOf(status.name())`, so
  renaming a constant in one enum breaks the other at runtime. The test calls
  `next` for all 8 statuses, so it would fail immediately. Accepted and covered
  by tests.
- **Static facade kept on purpose.** `PaymentStateMachine.next(status, trigger)`
  stays static so the 61 tests did not change during the refactor.
- **Not persisted.** Only the `PaymentStatus` value is stored in the database,
  never a state object.

## 5. Final code
- `PaymentStatus.java`, `PaymentTrigger.java` (values)
- `PaymentState.java` (interface), `PaymentStates.java` (the 8 states)
- `PaymentStateMachine.java` (entry point used by the tests)
- Tests: `src/test/java/com/paylink/payments/PaymentStateMachineTest.java`
  (61 tests: 9 allowed, 47 forbidden, final states, 2 named cases)

## TDD evidence (brief item 2)
| Step | Commit | Message |
|---|---|---|
| Red | `b593818` | test: define allowed and forbidden payment transitions (red) |
| Green | `4bc77b4` | feat: enforce the allowed payment transitions (green) |
| Refactor | `6e035e2` | refactor: replace the transition switch with State pattern objects |