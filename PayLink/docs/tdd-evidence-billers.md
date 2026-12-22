# TDD evidence: biller adapters (Person 3)

Three features were built test first: the AquaCo adapter, the ElectroCo adapter (v1, then the v2
change request) and the TopUpNet adapter with its callback. Every hash below is on `main` and was
read from `git log --reverse --no-merges` on the adapter folders (`src/main` and `src/test`).
All commits are from 2026-12-12 and carry `AI: Claude`.

How to check: `git show --name-only <hash>` shows that a `test:` commit changes only files under
`src/test`, and a `feat:` or `refactor:` commit changes only files under `src/main`, with one
exception: `ef05f9d` (the `BillerAdapters` test) also changes `src/main/resources/application.properties`.

## 1. AquaCo adapter

| Cycle | red (`test:`) | green (`feat:`) | refactor |
|---|---|---|---|
| Result codes: 00 is CONFIRMED, other codes REFUSED, request format | `b7c1f7c` | `7e68925` | |
| A slow, broken or unreadable answer is UNKNOWN | `cc8f82b` | `69a4acf` | |
| Customer input is XML-escaped | `70f2539` | `4cc764b` | `43d7823` moves XML building and parsing into `AquaCoXml`, tests unchanged |
| Inquiry returns the amount due or fails clearly | `e90f6e5` | `bd9b499` | |

What the red phase caught: the first green (`7e68925`) threw `IllegalStateException` on a
timeout, which would let `payments` treat a payment AquaCo may have received as failed. The
second test (`cc8f82b`) failed on that code (3 failures out of 134 tests) and `69a4acf` fixed it.

## 2. ElectroCo adapter (v1, then v2)

| Cycle | red (`test:`) | green (`feat:`) | refactor |
|---|---|---|---|
| v1 pay: PAID is CONFIRMED, REJECTED is REFUSED | `24a4b1d` | `e48fcf3` | |
| Doubtful answers and unknown statuses are UNKNOWN | `12ac81c` | `9a51dee` | |
| v1 inquiry | `8f133a3` | `406acf3` | `e2d6006` replaces status strings with the `ElectroCoStatus` enum |
| v2 request signing (HMAC-SHA256) | `3d8f634` | `21021bf` | |
| v2 contract: new field names, piasters, signed requests | `56270e1`, then `0e3bb53` | `957674c` | |

What the red phase caught: the first green treated any status other than PAID as REFUSED. The
test `anUnrecognisedStatusMeansUnknownNotRefused` failed on it and `9a51dee` fixed it.

Honest notes:

- `56270e1` is the red commit of the v2 change, but one of its test files was broken (a
  compile error unrelated to the missing constructor). `0e3bb53` repaired that file. The tests
  were checked at that point and failed only because `ElectroCoAdapter` had no three-argument
  constructor.
- v2 replaces v1 inside `billers/electroco`. `git diff --stat feat/billers-electroco..HEAD`
  showed 9 files, all in that folder (see `docs/billers.md`).

## 3. TopUpNet adapter and callback

| Cycle | red (`test:`) | green (`feat:`) | refactor |
|---|---|---|---|
| ACCEPTED is PENDING, REJECTED is REFUSED, request format | `c802287` | `52441cb` | |
| Doubtful answers and unknown statuses are UNKNOWN | `b4c39d9` | `7a522fe` | `5ddd52f` extracts `postJson` |
| Callback handler: SUCCESS is CONFIRMED, FAILED is REFUSED, unreadable is not passed on | `ed4937a` | `1cf2819` | |
| `POST /callbacks/topupnet` endpoint | `5f70665` | `93f649d` | |

What the red phase caught: the first green (`52441cb`) again threw an exception on a timeout
and turned an unknown status into REFUSED. Five new tests failed (4 errors, 1 failure) and
`7a522fe` fixed it. The same mistake had already been fixed in AquaCo and ElectroCo, which is
why the rule is now written in `docs/billers.md`.

## What is not red-green

- `NewBillerTest` (hard case 8) and `SlowBillerTest` (hard case 2) are characterization
  tests. The behaviour already existed, so they passed at once. They were added in the PR
  `test/billers-hard-cases` and are not counted above.
- `BillerConfigTest` and the wiring were test first (`ef05f9d` red, then the green commits on
  `feat/billers-wiring`).