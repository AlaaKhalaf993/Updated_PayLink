# Contributing

## Branches
`feat/<module>-<short-name>`, `fix/...`, `docs/...`, `ci/...`

## Commit prefixes
| Prefix | Use |
|---|---|
| `test:` | A failing test (TDD red) |
| `feat:` | Code that makes it pass (green) |
| `refactor:` | Cleanup, tests still green |
| `fix:` | Bug fix |
| `docs:` `ci:` `chore:` | The rest |

## TDD rule (graded)
For a TDD feature, three separate commits in this order:
1. `test: payment rejects Completed -> Failed`  (red)
2. `feat: enforce allowed payment transitions`  (green)
3. `refactor: extract transition table`

Push the failing-test commit too, even if CI turns red on it.
Merge PRs with "Merge commit" or "Rebase and merge", never squash.

## AI rule
If AI wrote more than half of a change, add to the commit message:
`AI: <tool name>`

## Reviews
1 reviews 2, 2 reviews 3, 3 reviews 4, 4 reviews 1. No self-merge.