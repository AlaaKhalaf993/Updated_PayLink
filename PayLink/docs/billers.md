# Billers module

The billers module hides each biller behind one port, `BillerAdapter`
(`inquire` and `pay`). `payments` only knows the port, `BillerOutcome` and the
factory `BillerAdapters`.

The brief gives no wire contract for the billers (only "SOAP-style XML",
"REST and JSON", "asynchronous"). The contracts below are our own definition.
The mock servers in `mocks/` follow them exactly.

## Outcomes

| Outcome | Meaning | What payments does |
|---|---|---|
| CONFIRMED | The biller paid | Complete the payment |
| REFUSED | The biller clearly refused | Fail the payment, release the hold |
| PENDING | The biller accepted, the result comes later by callback | Keep the payment in SENT_TO_BILLER |
| UNKNOWN | The answer cannot be trusted (timeout, network error, HTTP error, unreadable body, unknown status) | Keep the hold, wait for a callback or a re-query, never refund automatically |

Rule: only an explicit, readable refusal is REFUSED. Everything doubtful is
UNKNOWN, because the biller may have received the payment (hard case 2, US-13).
For `inquire` nothing has moved, so a doubtful answer throws
`BillerUnavailableException` (US-08.3) and an unknown account throws
`BillNotFoundException` (US-08.2).

## AquaCo (water): XML over HTTP, answers in 2 to 4 seconds

- `POST /inquiry` with `<InquiryRequest><AccountNumber>..</AccountNumber></InquiryRequest>`
- `POST /pay` with `<PayRequest><Reference/><AccountNumber/><Amount/></PayRequest>`
- Answer: `<PayResponse><ResultCode>..</ResultCode></PayResponse>`; the inquiry answer also has `<AmountDue>`
- Codes: `00` success, `E101` account not found, `E102` payment above the bill, any other code is a refusal
- Amounts are in pounds with two decimals. Customer input is XML-escaped.

## ElectroCo v2 (electricity): JSON over HTTP, piasters, signed

- `POST /v2/inquiry` with `{"meter":"M-1"}`; answer `{"result":"OK","amountPiasters":18050}` or `{"result":"NOT_FOUND"}`
- `POST /v2/payments` with `{"transactionRef":"PAY-0001","meter":"M-1","amountPiasters":18050}`; answer `{"result":"PAID"}` or `{"result":"REJECTED"}`
- Every request carries `X-Signature`: HMAC-SHA256 of the body, lowercase hex, with the shared secret
- PAID is CONFIRMED, REJECTED is REFUSED, anything else is UNKNOWN. A v1-shaped answer is no longer trusted.
- The secret comes from `ELECTROCO_SECRET`. The default `dev-secret` is for the mock only.

### Change request evidence (v1 to v2)

v2 replaced v1 inside the `billers/electroco` package. Result of
`git diff --stat feat/billers-electroco..feat/billers-electroco-v2`:
9 files changed, 288 insertions, 190 deletions, all under `billers/electroco`
(main code and tests). `git diff --name-only` outside that folder is empty:
`Money`, `BillerAdapter`, `BillerOutcome`, `payments`, `fees` and the catalog
were not touched. `ElectroCoJson` is the only class that knows the wire format.

## TopUpNet (mobile top-up): REST and JSON, asynchronous

- `POST /topup` with `{"reference":"PAY-0001","phone":"01012345678","amount":"50.00"}`
- Answer `{"status":"ACCEPTED"}` (PENDING) or `{"status":"REJECTED"}` (REFUSED)
- Later TopUpNet calls `POST /callbacks/topupnet` with `{"reference":"..","status":"SUCCESS"}` (CONFIRMED) or `"FAILED"` (REFUSED)
- A callback that cannot be read is answered 400 and not passed on, so the payment stays PENDING instead of being refused by mistake.
- Repeated callbacks are all passed to `BillerCallbackListener`; payments ignores the ones that arrive after the payment is settled (hard case 6).
- `inquire` throws `UnsupportedOperationException`: a top-up has no bill to look up.

## Configuration

Set in `application.properties` (environment variables with defaults):
`BILLER_TIMEOUT` (10s), `AQUACO_BASE_URL`, `ELECTROCO_BASE_URL`,
`ELECTROCO_SECRET`, `TOPUPNET_BASE_URL`. Test values are in
`src/test/resources/application.properties`, which overrides main during tests.

## Adding a biller (hard case 8)

1. Write the adapter in its own package, implementing `BillerAdapter`.
2. Add one line to the map in `BillerConfig`.
3. Add the biller and its service in a Flyway migration.

No existing class changes. `NewBillerTest` shows this.

## Mocks

`mocks/AquaCoMock.java`, `ElectroCoMock.java` and `TopUpNetMock.java` run in
docker compose on host ports 9081, 9082 and 9083. Special accounts give the
hard cases: `ACC-HANG` and `M-HANG` never answer in time, `01011111111` sends
the same callback twice, `01000000000` never sends a callback.
Checked end to end: ACCEPTED, then the callback, then "Biller result ...
CONFIRMED" in the app log.

## Known limits

- The contracts are ours, not the billers'. If the real ones differ, only the
  adapter package of that biller changes.
- NetCo (optional) is seeded in the database but has no adapter yet.
- The callback endpoint uses a logging placeholder until `payments` provides
  its own `BillerCallbackListener`.