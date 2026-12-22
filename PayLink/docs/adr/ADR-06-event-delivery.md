# ADR-06: Event publication and the delivery guarantee
 
- Status: Accepted, with a known gap. At-most-once in-process; at-least-once on the broker since 18 Dec 2026, and the notification consumer drops a redelivery by `eventId`. No outbox: a process that dies between storing the payment and sending the event still loses that notification.
- Related: ADR-02 (transport), ADR-07 (idempotency), ADR-09 (errors)
 
## Context
 
A payment reaches a new state, and the notification and the reconciliation trigger hang off it. The event must not leave before the new state is stored, and a failing consumer must not break or undo a payment that may already have reached the biller.
 
## Decision
 
Publish right after the payment's new state is stored (`PaymentService.publish(store(...))`). `PaymentService` has no surrounding transaction, so the row is already committed when the event leaves. In-process listeners are `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`: when a transaction is open they wait for its commit, and when none is open they run at once. The reconciliation listener opens its own transaction (`REQUIRES_NEW` in `ReconciliationService.reconcile`). No transactional outbox.
 
In-process, that gives **at-most-once** delivery: the event exists only in the JVM's memory between the store and the listener call, so a crash in that window loses it, and no crash produces a duplicate.
 
On the broker (ADR-02) the guarantee becomes **at-least-once**: the consumer acknowledges after its listener returns, and a redelivery is possible after a consumer failure. Duplicates then become the consumer's problem, not the transport's: the notification consumer drops a redelivered event by its `eventId`.
 
## Alternatives rejected
 
- **Publish before storing the new state.** A consumer could look for a payment that is not there yet, and a failed store would leave an event for something that never happened.
- **Let a consumer's failure travel back into the payment path.** A notification failure must not break a payment that already reached the biller. The biller does not roll back. `NotificationObserver` catches `RuntimeException` and records the failure on the notification instead (ADR-09).
- **Transactional outbox.** An event row written in the same transaction as the payment, and a relay that polls and publishes it. It closes the loss window in both transports. Rejected for now because it adds a table, a poller and a cleanup job for a window that only exists between the store and the send.
 
## Consequences
 
- **The gap, stated plainly:** a process that dies between storing the payment and sending the event loses that notification, on either transport, because there is no outbox. The money is safe (the payment is committed), and reconciliation still catches the settlement later, so the loss is the message, not the balance.
- **Duplicates on the broker.** `ReconciliationService` is idempotent per (biller, file date): a file that was reconciled before returns its existing report instead of running twice. The notification consumer checks `eventId` before it handles an event, so a redelivery does not produce a second notification. ADR-07's idempotency is on the payment request, so this guard is the consumer's own.
- The outbox stays the named fix if the team ever needs both guarantees at once. It is the alternative to reach for, not a new decision to invent later.
 
## Inferred
 
The at-least-once wording for the broker is how RabbitMQ behaves with consumer acknowledgements. The at-most-once wording for the in-process transport follows from the code.
 