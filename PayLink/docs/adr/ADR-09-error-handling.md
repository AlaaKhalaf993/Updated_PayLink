# ADR-09: Failures are values at the boundaries, and side effects never break the payment

Status: Accepted
Deciders: team (Phase 2); the timeout-to-UNKNOWN mapping is inferred

## Context
Three kinds of failure meet in one payment: the customer's input (amount, limit, balance), the biller (timeout, refusal, no answer), and our own side effects (notification, reconciliation). Only the first is clearly a failure. A biller timeout is not: the biller may have taken the money. A notification failure is not the payment's problem at all.

## Decision
1. Payment failures are stored, not thrown at the customer: payments.failure_reason is set for REJECTED and FAILED and is shown in the message (FR-22).
2. A biller timeout or an ambiguous answer leaves the payment UNKNOWN. It is not marked FAILED until the settlement file says so (ADR-05).
3. Side effects never propagate into the money path. NotificationObserver catches RuntimeException, logs with the payment id and reference, and lets the payment finish; the notification records its own failure_reason and ends UNDELIVERED (ADR-04).
4. Across module boundaries, a module returns a result or raises its own exception type; nothing catches a foreign exception type to make it disappear.
5. Anything unexpected is logged with the identifiers needed to find the payment: paymentId, reference, and the status it was in.

## Consequences
- A customer is never told "failed" when the biller may have charged. The cost is an UNKNOWN payment that needs the settlement file to close.
- No provider outage can fail a payment, and no listener exception can roll one back.
- Catching in a listener can hide a bug. The rule is that the catch always logs with identifiers; a silent catch is a defect.
- UNKNOWN needs an owner and a process. Reconciliation is that process, and it only runs when a file arrives.
- The failure reason is customer-facing text, so it must stay readable, not a stack trace or an enum name.

## Alternatives considered
- Fail fast and let the caller retry. Rejected: a retry after a biller timeout is how customers get charged twice (ADR-07 exists for the same reason).
- One global exception handler that maps everything to a 500. Rejected: it loses the reason the customer must see, and it treats a biller timeout as our bug.
- Retry the biller call inside the payment transaction until it answers. Rejected: it holds the transaction and the funds while a third party decides.

## Traceability
FR-22, US-13.3, hard cases 5 and 7, glossary (failure_reason, UNKNOWN), ERD v2 (payments.failure_reason), NotificationObserver.java, NotificationDispatcher.java.

## Note on the inferred part
The states and the failure-reason field are the team's. The mapping "biller timeout or ambiguous answer becomes UNKNOWN, not FAILED" is our reading of the state list plus Q-02 and Q-06 in the requirements. Confirm it with the payments owner before submitting.