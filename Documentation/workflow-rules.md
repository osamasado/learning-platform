# Git / Workflow Rules

Project-agnostic rules for how work gets implemented and committed. Copy this file into any other
project's `Documentation/` (or paste into its `CLAUDE.md`) to apply the same workflow there.

## Branching

- The default branch is **`master`**, not `main`.
- Every feature, task, or issue is implemented on its **own feature branch**, checked out fresh from
  `master` — never committed directly to `master`.
- Suggested branch naming: `feature/<issue-number>-<short-slug>` (e.g.
  `feature/6-persist-trial-bookings-and-contact`).
- Before starting a new issue, make sure the previous one's branch is in the state the project owner
  wants (merged, open PR, or explicitly parked) and start the new branch from an up-to-date `master`.

## Committing

- **Never commit or push without the project owner's explicit go-ahead.** Implement and verify the
  change (build, tests, manual check), then stop and report what's ready — wait to be told to commit,
  and separately wait to be told to push.
- **Split work into multiple commits grouped by logical context** — do not land an entire issue as one
  commit. A typical issue's commits look like:
  1. Schema/migration change
  2. Entities / repositories / data-layer code
  3. Service / business logic
  4. Controller / API wiring (or frontend component wiring)
  5. Tests
  6. Documentation (task write-up, overview/README updates)
  Not every issue needs all six — split along whatever logical boundaries actually exist in that
  change, but don't collapse genuinely separate concerns into one commit just for convenience.
- Do not add AI attribution (e.g. `Co-Authored-By: <assistant>`) to commit messages, unless the
  project owner asks for it.

## Pull requests

- When asked to push and open a PR, target `master` and link the PR to the issue it closes (e.g.
  `Closes #6`).
- Wait for the project owner to say when a PR should be merged — don't merge proactively.
