# Task 6: CI build and test workflow (issue #12)

## What was done

Added `.github/workflows/ci.yml`, a single GitHub Actions workflow with two independent jobs that run
on every push to `master` and every pull request targeting `master`:

- **`backend`**: sets up JDK 25 (Temurin), caches `~/.m2/repository`, and runs `./mvnw -B test`.
  Testcontainers-based integration tests need Docker, which `ubuntu-latest` runners provide out of the
  box — no extra setup needed.
- **`frontend`**: sets up Node 22, caches npm's dependency cache keyed on `frontend/package-lock.json`,
  runs `npm ci`, then `npm run lint` (oxlint) and `npm run build` (`tsc -b && vite build` — type-checks
  and bundles; there's no frontend test suite yet).

Both jobs run in parallel and are independent — a backend failure doesn't block the frontend job from
reporting its own result, and vice versa.

## Why not also run SonarQube scans in CI

Issue #15's self-hosted SonarQube setup requires an authenticated token and a reachable server
(`localhost:9000` on a dev machine, not something a GitHub-hosted runner can reach without exposing the
SonarQube instance to the internet). Wiring that in is a separate, deliberate follow-up — not part of
this task — and would need a publicly reachable SonarQube instance (or a self-hosted runner) plus a
`SONAR_TOKEN` repository secret.

## Verification performed

- `./mvnw test` — 25/25 tests pass locally (same suite the `backend` job runs).
- `npm run lint` — passes locally (one pre-existing warning, not an error; exit code 0).
- `npm run build` — passes locally (`tsc -b && vite build` completes, bundle is produced).
- The workflow itself was **not** run on GitHub Actions in this session — that happens automatically
  once this branch's PR is opened. Confirm both jobs go green on the PR before merging.

## Known limitations

- No SonarQube scan in CI (see above) — still a manual step per `Documentation/tasks/04-self-hosted-sonarqube.md`.
- No frontend test suite exists yet, so the frontend job only lints and type-checks/builds; there's
  nothing to run coverage against.
- No caching for the Testcontainers-pulled Postgres image between runs — each CI run re-pulls it. Not
  worth optimizing until build times actually become a problem.

## Recommended next task

Watch the first PR's Actions run to confirm both jobs pass on GitHub's infrastructure (not just
locally). After that, consider branch protection requiring these checks to pass before merge — right
now `master` requires a review but not a passing CI run.
