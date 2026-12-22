# Adapter + Factory — biller integrations

Where: `com.paylink.billers` (`BillerAdapter`, `BillerAdapters`, `BillerConfig`) with one
package per biller (`aquaco`, `electroco`, `topupnet`).
Owner: Person 3. The payments module only sees `BillerAdapters` and `BillerAdapter`.

## The problem

Three billers, three protocols that share nothing:

- ElectroCo v2: REST with JSON, amounts in piasters, every request signed with HMAC-SHA256.
- AquaCo: SOAP with XML, slow (2 to 4 seconds), and a refusal is a business answer, not an error.
- TopUpNet: REST that answers "accepted" and then calls back later on a separate endpoint.

The payment flow must not know any of that. It needs two questions answered in PayLink's own
language: "what does this customer owe?" and "did the payment go through?".

There is also the eighth hard case: adding a new biller must be integration plus configuration,
and nothing else.

## Code before (from the prompt log)

There is no earlier version of this module in the repository: the integrations were written
with the port first. What the log does show is the first AI answers, which were wrong:

- 2026-12-08: asked what to build, the AI proposed a `BillerClient` interface with three
  outcomes (CONFIRMED, REFUSED, NO_ANSWER). The glossary names the interface `BillerAdapter`
  and architecture.md defines four outcomes (CONFIRMED, REFUSED, PENDING, UNKNOWN). The AI had
  not seen either file, so the proposal was not used.
- 2026-12-12: the first green commit of each `pay` threw `IllegalStateException` on a timeout
  or unreadable answer, and treated any status other than the success one as REFUSED.
  Written first as failing tests (commits `70f2539`, `12ac81c`, `b4c39d9`), then fixed so that
  only an explicit success or refusal is trusted and everything doubtful is UNKNOWN
  (commit `69a4acf` for AquaCo).

## What was produced, and the critique

The biller integrations were built with AI assistance and logged by their owner: see
`docs/prompt-log.md`, the Person 3 entries from 2026-12-08 onwards, and the two entries from
2026-12-12 that ask for the first green commit of `AquaCoAdapter.pay` and `TopUpNetAdapter.pay`.

The critique that matters is about the boundary between "answer" and "error". The adapter
interface makes that explicit in two different methods:

```java
BillerOutcome pay(BillerPayment payment);   // never throws for a slow or failing biller
BillInfo inquire(BillInquiry inquiry);      // throws BillNotFoundException or BillerUnavailableException
```

A payment that times out is `UNKNOWN`, not an exception, because ElectroCo may have received it
and the money is already held. An inquiry that times out is an exception, because nothing has
moved yet and the customer can simply try again. Getting this backwards is how a system charges
someone twice, so the distinction is in the port, not in each caller.

## Final code

The port:

```java
public interface BillerAdapter {
    BillInfo inquire(BillInquiry inquiry);
    BillerOutcome pay(BillerPayment payment);
    default Optional<BillerOutcome> status(Reference reference) { return Optional.empty(); }
}
```

The factory is a map, and adding a biller is one line in it:

```java
@Bean
public BillerAdapters billerAdapters(...) {
    return new BillerAdapters(Map.of(
            new BillerId("AQUACO"), new AquaCoAdapter(aquaCoUrl, timeout),
            new BillerId("ELECTROCO"),
            new ElectroCoAdapter(electroCoUrl, timeout, electroCoSecret),
            new BillerId("TOPUPNET"), new TopUpNetAdapter(topUpNetUrl, timeout)));
}
```

```java
public BillerAdapter forBiller(BillerId billerId) {
    BillerAdapter adapter = adapters.get(billerId);
    if (adapter == null) {
        throw new UnknownBillerException(billerId);
    }
    return adapter;
}
```

## Why this is Adapter + Factory

Adapter: each biller class converts one protocol into the same two PayLink calls, and owns its
own failure mapping. Factory: `BillerAdapters` holds the map from a biller id to its adapter, so
the caller never constructs an adapter and never names a protocol. Hard case 8 is answered by
the map: a new biller is a new class plus one entry in `BillerConfig`, and no change to
`PaymentService`.

## What it costs

The factory is closed over a fixed set at startup, so a biller cannot be added at runtime
without a restart. That is acceptable for this project and is written down as an assumption
rather than hidden. The map also means a typo in a biller code becomes an `UnknownBillerException`
at request time, not at startup: a startup check that the seeded `billers.code` values all have
an adapter would catch it earlier.

## Evidence from the commit history and the log

- TDD order on `feat/billers-aquaco`: test, then feat, then refactor. For the XML escaping, the
  AI itself pointed out that the account number was put into the request unescaped; the
  failing test is `70f2539`, the fix `4cc764b`, and the clean-up `43d7823` moved the XML
  code into `AquaCoXml` with the tests unchanged.
- The same mistake (an exception or a refusal instead of UNKNOWN) happened in all three
  adapters on the first green, which is why the rule is written in the port and in
  `docs/billers.md`, not left to each author.
- The port later gained one method, `default Optional<BillerOutcome> status(Reference)`
  (FR-13, added by Person 4 in `6120ab8`). It returns empty unless an adapter overrides it.
  None of the three adapters does yet, so an UNKNOWN payment is not re-queried through the
  adapters today and is left for reconciliation.
- Seeded but not wired: migration V2 inserts the biller `NETCO`, and `BillerConfig` has no
  adapter for it. A payment to NETCO would fail with `UnknownBillerException` at request
  time. This is the typo/forgotten-biller risk above, present in the project right now.
- Hard case 8 is checked by `NewBillerTest` (a new adapter is registered in the map and no
  existing class changes). It did not fail first, because the behaviour already existed.
