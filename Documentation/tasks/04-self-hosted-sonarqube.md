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
- `backend/pom.xml`: added the `sonar-maven-plugin` and a stable `sonar.projectKey`/`sonar.projectName`,
  so `./mvnw sonar:sonar` analyzes the Java backend with full, accurate classpath/binaries information
  (the thing a Maven-aware plugin does far better than a generic scanner guessing at a classpath).
- `sonar-project.properties` (repo root): scopes a **separate** generic-scanner pass to
  `frontend/src` only, using the **same** `sonar.projectKey` as the backend's Maven analysis, so
  SonarQube merges both languages into one project dashboard instead of creating two unrelated
  projects.

## Why two different analysis mechanisms for one project

Java analysis benefits enormously from the Maven plugin knowing the exact compiled classes and
dependency classpath — that's what makes bytecode-level and some dataflow checks possible. A generic
CLI scanner can analyze Java too, but only by being handed `sonar.java.binaries`/`sonar.java.libraries`
by hand, which is fragile and easy to let drift from the real build. TypeScript/React source doesn't
have that problem — the generic scanner analyzes it directly from source with no compiled-artifact
step needed. So: Maven plugin for `backend/`, generic scanner for `frontend/`, same project key.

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

### What was *not* verified, and why

Running an actual `./mvnw sonar:sonar` analysis against the server needs an authenticated token, which
requires either changing the default `admin`/`admin` password and generating a token through the UI,
or calling the token-generation API with those default credentials. The latter is exactly the kind of
"authenticate with default/shared credentials" action this project's own working instructions (and
this session's tooling) treat as something to not script — consistent with how this task's scope was
written from the start ("Document the one-time manual setup... since that can't be safely scripted
with default credentials"). So: **the server is confirmed up and healthy, but a full scan has not
been run in this session.** That first scan is a manual one-time step — see below — and whoever runs
it should confirm it actually completes and a project page appears before treating this as fully done.

## One-time manual setup (do this before the first scan)

1. Open http://localhost:9000, log in with `admin` / `admin`.
2. You'll be forced to set a new password immediately — do that.
3. Create a project manually with the key `learning-platform` (matching `sonar.projectKey` in both
   `backend/pom.xml` and the root `sonar-project.properties`), or just run the first analysis below and
   let SonarQube auto-create the project from the incoming key.
4. Generate a user token: **My Account → Security → Generate Token**. Copy it — it's shown once.
5. Export it as an environment variable (never commit it):
   ```bash
   export SONAR_TOKEN=<paste-token-here>
   ```

## Running an analysis

Backend (Java, via the Maven plugin):

```bash
cd backend
./mvnw -q test sonar:sonar -Dsonar.host.url=http://localhost:9000 -Dsonar.token=$SONAR_TOKEN
```

Frontend (TypeScript, via the official scanner CLI image — no local install needed):

```bash
docker run --rm \
  -e SONAR_HOST_URL=http://host.docker.internal:9000 \
  -e SONAR_TOKEN=$SONAR_TOKEN \
  -v "$(pwd):/usr/src" \
  sonarsource/sonar-scanner-cli:12.3.0.4285_8.1.0
```

This reads the root `sonar-project.properties` automatically (mounted at `/usr/src`).

## Known limitations

- No scan has actually been run end-to-end yet (see above) — that's the project owner's next step.
- No code coverage is wired up (no Jacoco plugin for the backend, no coverage reporter for the
  frontend), so SonarQube will show 0% coverage until that's added separately.
- Not integrated into CI yet (issue #12 is still open and separate from this).
- `sonarqube/compose.yaml` uses fixed `sonarqube`/`sonarqube` dev credentials for SonarQube's own
  internal Postgres — fine for a local, non-internet-exposed dev tool; would need real secrets
  management if this were ever exposed beyond localhost.

## Recommended next task

Project owner: complete the one-time login/token setup above and run the first analysis for real,
then confirm the project dashboard looks right. After that, issue #12 (CI) could wire this into the
pipeline; separately, adding Jacoco (backend) and a coverage reporter (frontend) would make the
coverage numbers meaningful instead of 0%.
