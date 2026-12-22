## Reconciliation

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/reconciliation/settlement-files` | Submit one settlement file and reconcile it; returns the report and its differences |
| GET | `/api/v1/reconciliation/reports` | The 50 most recent reports |
| GET | `/api/v1/reconciliation/reports/{reportId}` | One report with its differences |

A settlement file is keyed on `(billerId, fileDate, fileRef)`: the same key twice is the same file
and the second one is ignored, while a new `fileRef` is processed even on the same day.
