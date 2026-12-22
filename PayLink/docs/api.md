# PayLink API

Base URL when running locally: `http://localhost:8081`.
Interactive version: `/swagger-ui.html`. Raw OpenAPI document: `/v3/api-docs`.

Admin endpoints read the acting account from the `X-Actor` header (a UUID of an existing
account). There is no authentication yet, so the header is trusted.

## Accounts and wallets

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/accounts` | Register a customer: account plus an EGP wallet |
| GET | `/api/v1/accounts/{accountId}` | Read one account |
| PATCH | `/api/v1/accounts/{accountId}/verification` | Upgrade to VERIFIED |
| PATCH | `/api/v1/accounts/{accountId}/block` | Block an account, optionally until a time |
| PATCH | `/api/v1/accounts/{accountId}/unblock` | Unblock an account |
| GET | `/api/v1/wallets/{accountId}/balance` | Available and held balance |
| GET | `/api/v1/wallets/{accountId}/transactions` | Ledger history |
| POST | `/api/v1/wallets/{accountId}/topups` | Top up from a simulated card or agent cash |

## Catalog

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/billers` | Active billers |
| GET | `/api/v1/billers/{billerId}/services` | Services of one biller |
| GET | `/api/v1/services/{serviceId}` | One service |
| GET | `/api/v1/services/{serviceId}/fields` | Input fields the customer must supply |
| POST | `/api/v1/admin/billers` | Add a biller |
| PUT | `/api/v1/admin/billers/{billerId}` | Edit a biller |
| PATCH | `/api/v1/admin/billers/{billerId}/status` | Enable or disable a biller |
| POST | `/api/v1/admin/billers/{billerId}/services` | Add a service |
| PUT | `/api/v1/admin/services/{serviceId}` | Edit a service |
| PATCH | `/api/v1/admin/services/{serviceId}/status` | Enable or disable a service |
| PUT | `/api/v1/admin/services/{serviceId}/fields` | Replace the required input fields |

## Fees, promotions and limits

| Method | Path | Purpose |
|---|---|---|
| PUT | `/api/v1/admin/fees/{billerCode}` | Set the fee rule of a biller |
| POST | `/api/v1/admin/promotions/{billerCode}` | Add a promotion |
| PUT | `/api/v1/admin/fraud/limits` | Set the daily and velocity limits |

## Payments

These are under `/api/payments`, not `/api/v1`. A known inconsistency, kept because the smoke
test and the demo script use the current path.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/payments` | Pay a bill. Requires an `Idempotency-Key` header |
| GET | `/api/payments/inquiry` | Ask the biller what is owed, plus the fee and total |
| GET | `/api/payments/{id}` | One payment |
| GET | `/api/payments?reference=` | Find a payment by its reference |
| GET | `/api/payments/{id}/history` | Status history |

A payment request:

    curl -s -X POST http://localhost:8081/api/payments \
      -H 'Content-Type: application/json' \
      -H 'Idempotency-Key: demo-1' \
      -d '{"accountId":"<uuid>","billerCode":"ELECTROCO","serviceCode":"ELECTRICITY",
           "billerAccountRef":"meter-1","amount":180.50}'

The same `Idempotency-Key` with the same body returns the same payment. The same key with a
different body is refused.

## Refunds

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/payments/{paymentId}/refunds` | A customer asks for a refund of a completed payment |
| PATCH | `/api/v1/admin/refunds/{refundRequestId}` | A support user approves or rejects it |

A refund never changes the payment from COMPLETED; it appends REVERSAL ledger entries and reverses
the agent commission.

## Admin reports

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/admin/reports/daily-totals?date=YYYY-MM-DD` | Number and amount of payments, fees earned, commissions paid and failures per biller for one day |

Only an account whose role is ADMIN may read it; anything else answers 403. A day with no payments
answers zeros, not nulls.

## Callbacks

| Method | Path | Purpose |
|---|---|---|
| POST | `/callbacks/topupnet` | TopUpNet reports the final outcome of a payment it accepted asynchronously |

A repeated callback is safe: the payment is settled once.
