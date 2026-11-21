# Task 4: Self-hosted SonarQube (issue #15)

## Why self-hosted, not SonarCloud

This repo is private, and SonarCloud's free plan only analyzes public repositories — analyzing a
private repo on SonarCloud requires a paid plan. Running SonarQube Community Edition self-hosted via
Docker Compose keeps the repo private at no cost.

## What was done

- `sonarqube/compose.yaml`: SonarQube Community Edition + its own dedicated Postgres instance for
  SonarQube's internal metadata (deliberately **not** sharing the app's `backend/compose.yaml`
  Postgres — SonarQube's schema has nothing to do with the application's, and mixing them would make
  both harder to reason about and reset independently).
- `backend/pom.xml`: added the `sonar-maven-plugin` and a stable `sonar.projectKey`/`sonar.projectName`
  (`learning-platform-backend`), so `./mvnw sonar:sonar` analyzes the Java backend with full, accurate
  classpath/binaries information (the thing a Maven-aware plugin does far better than a generic scanner
  guessing at a classpath).
- `sonar-project.properties` (repo root): scopes a **separate** generic-scanner pass to
  `frontend/src` only, under its own project key (`learning-platform-frontend`).

## Two separate SonarQube projects, one per language

Backend and frontend are analyzed as **two distinct SonarQube projects** (`learning-platform-backend`
and `learning-platform-frontend`), not merged into one dashboard. This was a deliberate choice: each
language's issues, quality gate, and history are easier to review independently, and a failing quality
gate on one doesn't get lost in the noise of the other.

Java analysis benefits enormously from the Maven plugin knowing the exact compiled classes and
dependency classpath — that's what makes bytecode-level and some dataflow checks possible. A generic
CLI scanner can analyze Java too, but only by being handed `sonar.java.binaries`/`sonar.java.libraries`
by hand, which is fragile and easy to let drift from the real build. TypeScript/React source doesn't
have that problem — the generic scanner analyzes it directly from source with no compiled-artifact
step needed. So: Maven plugin for `backend/`, generic scanner for `frontend/`, each with its own
project key.

## A real environment issue hit while setting this up

The first `docker compose up -d` attempt failed outright:

```
Error response from daemon: failed to create task for container: failed to create shim task:
OCI runtime create failed: runc create failed: sysctl "vm.max_map_count" is not in a separate
kernel namespace
```

SonarQube's bundled Elasticsearch officially wants `vm.max_map_count=262144`, and the natural way to
set that from Compose is a per-container `sysctls:` override — which is exactly what failed here.
On Docker Desktop with the WSL2 backend, `vm.max_map_count` isn't namespaced per-container, so Docker
refuses to even create the container rather than silently ignoring the setting. The fix was to drop
the `sysctls:` override from `compose.yaml` entirely (documented inline with the reasoning and the
real fix — raising it on the Docker Desktop WSL2 VM itself via
`wsl -d docker-desktop sysctl -w vm.max_map_count=262144` — in case a host where the default is too
low ever needs it) and let the container start with whatever the host's actual value already is. On
this machine that was sufficient; SonarQube started and reported `"status":"UP"` without complaint.

## Verification performed

- `docker compose up -d` — both containers started; confirmed with `docker compose ps`.
- `curl http://localhost:9000` → `200`.
- `curl -u admin:admin http://localhost:9000/api/system/status` → progressed from `"status":"STARTING"`
  to `"status":"UP"`, confirming SonarQube (not just its reverse proxy) fully booted, including its
  internal Elasticsearch.

### First scan — completed by the project owner

Generating a token requires changing the default `admin`/`admin` password and creating one through the
UI (or the token-generation API with those credentials) — that's exactly the kind of
"authenticate with default/shared credentials" action this project's working instructions treat as
something not to script, so it was left as a manual step. The project owner completed it: logged in,
set a new password, generated a user token, and ran both scans below successfully. Two separate
projects now exist on the server — `learning-platform-backend` and `learning-platform-frontend` —
each with its own dashboard.

## One-time manual setup (do this before the first scan)

1. Open http://localhost:9000, log in with `admin` / `admin`.
2. You'll be forced to set a new password immediately — do that.
3. Create the two projects manually with keys `learning-platform-backend` and
   `learning-platform-frontend` (matching `sonar.projectKey` in `backend/pom.xml` and the root
   `sonar-project.properties` respectively), or just run the analyses below and let SonarQube
   auto-create each project from its incoming key.
4. Generate a user token: **My Account → Security → Generate Token**. Copy it — it's shown once. (One
   token works for both scans; it's tied to your user account, not a specific project.)
5. Store it locally (never commit it): copy `sonarqube/.env.local.example` to `sonarqube/.env.local`
   (already gitignored) and paste your token into `SONAR_TOKEN=`. Then load it into your shell before
   running a scan:
   ```bash
   set -a && source sonarqube/.env.local && set +a
   ```
   Or, for a one-off session instead of a file, just export it directly:
   ```bash
   export SONAR_TOKEN=<paste-token-here>
   ```

## Running an analysis

Backend (Java, via the Maven plugin):

```bash
cd backend
./mvnw -q test sonar:sonar -Dsonar.host.url=http://localhost:9000 -Dsonar.token=$SONAR_TOKEN
```

Frontend (TypeScript, via the official scanner CLI image — no local install needed). Generate the
coverage report first; without `frontend/coverage/lcov.info` SonarQube reports 0% coverage:

```bash
(cd frontend && npm run test:coverage)
docker run --rm \
  -e SONAR_HOST_URL=http://host.docker.internal:9000 \
  -e SONAR_TOKEN=$SONAR_TOKEN \
  -v "$(pwd):/usr/src" \
  sonarsource/sonar-scanner-cli:12.3.0.4285_8.1.0
```

This reads the root `sonar-project.properties` automatically (mounted at `/usr/src`).

**On Windows, if running this from Git Bash:** Git Bash auto-converts POSIX-style paths in command
arguments to Windows paths, which mangles `/usr/src` into something like
`C:/Program Files/Git/usr/src` before Docker ever sees it — so the container starts with an empty
mount and the scanner fails with `You must define the following mandatory properties for 'Unknown':
sonar.projectKey` (it never found `sonar-project.properties`). Fix by disabling that conversion for
the command:

```bash
MSYS_NO_PATHCONV=1 docker run --rm \
  -e SONAR_HOST_URL=http://host.docker.internal:9000 \
  -e SONAR_TOKEN=$SONAR_TOKEN \
  -v "$(pwd):/usr/src" \
  sonarsource/sonar-scanner-cli:12.3.0.4285_8.1.0
```

## Code coverage (backend)

`backend/pom.xml` now includes the `jacoco-maven-plugin`, bound to run during `./mvnw test`:
`prepare-agent` instruments the JVM running the tests, and the `report` execution (bound to the
`test` phase) writes `target/site/jacoco/jacoco.xml`. `sonar.coverage.jacoco.xmlReportPaths` (also in
`pom.xml`) points the backend's `sonar:sonar` scan at that file, so the next scan will show real
coverage instead of 0%.

## Known limitations

- No coverage reporter for the frontend yet — there's no test suite to generate coverage from (issue:
  add a test runner, e.g. Vitest, first).
- Not integrated into CI yet (issue #12 is still open and separate from this).
- `sonarqube/compose.yaml` uses fixed `sonarqube`/`sonarqube` dev credentials for SonarQube's own
  internal Postgres — fine for a local, non-internet-exposed dev tool; would need real secrets
  management if this were ever exposed beyond localhost.

## Recommended next task

Both scans have been run and verified, each on its own project dashboard, and backend coverage is now
wired up via JaCoCo. Next: issue #12 (CI) could wire this into the pipeline; separately, adding a
frontend test runner and coverage reporter would make the frontend's coverage number meaningful too.
