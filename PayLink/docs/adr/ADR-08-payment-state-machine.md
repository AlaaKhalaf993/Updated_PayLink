# ADR-08: Payment state machine as one enum, not one class per state

- Status: Accepted
- Module: `payments` (owner: Person 2)
- Source of the detail: `docs/patterns/state.md`, brief section 2.5

## Context

A payment is in exactly one of 8 states (`INITIATED`, `FUNDS_HELD`, `SENT_TO_BILLER`, `COMPLETED`, `FAILED`, `UNKNOWN`, `REJECTED`, `REFUNDED`) and only 9 transitions are allowed. A wrong transition can double-charge, or refund money the biller already received: `UNKNOWN` must never be refunded directly. The rules therefore have to live in one place and be cheap to test exhaustively.

## Decision

Implement the State pattern with a single enum. `PaymentStates` has one constant per state, and each constant carries its own `next` behaviour behind the `PaymentState` interface. `PaymentStateMachine.next(status, trigger)` is the static entry point and throws `IllegalPaymentTransitionException` for any transition the table does not allow. Only the `PaymentStatus` value is persisted; no state object is stored.

The trigger type is named `PaymentTrigger`, not `PaymentEvent`, because `PaymentEvent` is already the message published to the broker. Reusing that name would have made two different things look like one.

## Alternatives rejected

- A plain `switch` with nested `if`s (the first TDD green step, commit `4bc77b4`). Every new state or trigger edits the same method, and the final states end up being whatever cases are missing.
- One class per state, which is what the AI refactoring answer proposed. The states hold no data and their behaviour is two or three lines, so eight files would add navigation cost without adding separation. The enum keeps the same open/closed property: a new state is a new constant with its own body, and the existing tests stay untouched.

## Consequences

- The class diagram shows one class per state. It has to be updated to the enum, or the ADR cited where the diagram shows classes. This is an open item, not a done one.
- `PaymentStates.of(status)` resolves through `valueOf(status.name())`, so renaming a constant in `PaymentStatus` breaks `PaymentStates` at runtime rather than at compile time. Accepted: a test calls `next` for all 8 statuses, so it fails immediately.
- The static facade keeps the 61 tests unchanged during the refactor. A static entry point is less injectable than a bean; accepted for a pure function over two values.

## Not inferred

Everything above is written down in `docs/patterns/state.md`. Nothing here needs a teammate's confirmation. The only open action is the class diagram update.