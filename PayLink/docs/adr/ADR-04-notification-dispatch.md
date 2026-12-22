# ADR-04: Notification dispatch and retries

- Status: Accepted
- Module: `notifications` (owner: Person 4)
- Related: FR-… (notification requirements), `NotificationDispatcher`

## Context

A payment event has to produce a notification on the customer's channel without the notification's fate touching the payment. Providers fail: an SMS gateway can time out or return an error, and that must not roll back or delay a payment that already succeeded.

## Decision

One `NotificationDispatcher` per delivery, holding one `NotificationSender` for the channel. `deliver` attempts the send, and on `NotificationSendException` it tries again, up to `MAX_RETRIES = 3` retries, so `MAX_ATTEMPTS = 4` in total. Every attempt calls `recordAttempt()`, so `retry_count` moves 0 → 3, matching the ER's maximum. A success marks the notification `SENT`; running out of attempts marks it `UNDELIVERED` with the failure reason.

The dispatcher never rethrows. A provider failure ends as a stored value on the notification, not as an exception travelling back into the payment path.

**These are notification retries only.** Payment retries do not exist in this codebase and are not part of the design: the payment state machine has no retry transition, and a payment that ends `FAILED` or `UNKNOWN` is settled through reconciliation, not by sending it to the biller again. Anything in the report that says "retries" should say "notification retries".

## Consequences

- The attempts are immediate and in the same thread: four tries with no delay and no backoff. A provider that is down for more than a few milliseconds is not covered by the retry loop; it ends `UNDELIVERED`.
- There is no scheduled re-send of an `UNDELIVERED` notification. Recovery is a human or a later feature, not this loop.
- Because the dispatcher swallows the exception, a notification failure is invisible to the caller apart from the stored status. That is the point, but it also means nobody is paged: the record is the signal.
- A broker (ADR-02) would move the retry out of the request thread entirely; until then the retry count is a property of the notification row, not of a queue.

## Not inferred

The retry numbers and the swallow are in the code. The "no payment retries" statement follows from the state machine in `docs/patterns/state.md`, which has no retry transition.