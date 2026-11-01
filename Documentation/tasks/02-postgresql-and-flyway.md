# Task 2: PostgreSQL and Flyway (issue #10)

## What was done

Replaced the in-memory seed data in `CourseService`/`ArticleService` (from task 1) with real
PostgreSQL persistence via Spring Data JPA, with Flyway managing the schema. Also folded in issue
#11 (Docker Compose for local Postgres) and the dev/prod profile split from `CLAUDE.md` Phase 1,
since — like in the reference project this repo's Documentation layout is modeled on — a working
Postgres+Flyway setup isn't meaningfully separable from "how do you actually run Postgres locally
to use it." Issue #11 is closed alongside this one.

## Why courses/articles only, not trial_bookings

`CLAUDE.md`'s data model lists `trial_bookings` as a table, but nothing in this codebase persists a
trial booking yet — `TrialBookingController` only validates and logs (see task 1). Adding a
`trial_bookings` table now, with no code to read or write it, would be exactly the kind of
speculative schema the project's own ground rules warn against. That table is deliberately left to
issue #6, which is the task that will actually need it.

## Dependencies added

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-data-jpa` | Hibernate/JPA + the `DataSource`/transaction machinery |
| `spring-boot-starter-flyway` | Wires Flyway into Spring Boot's startup. In Spring Boot 4.x this is a separate module from plain `flyway-core` |
| `flyway-database-postgresql` | Flyway's Postgres-specific dialect support (split out of `flyway-core` since Flyway 10) |
| `postgresql` | JDBC driver |
| `spring-boot-docker-compose` | Auto-starts/stops the `compose.yaml` Postgres container when running locally via `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` |
| `spring-boot-testcontainers` + `testcontainers-junit-jupiter` + `testcontainers-postgresql` | Tests run against a real, throwaway Postgres container instead of a fake database |
| `spring-boot-starter-data-jpa-test` | `@DataJpaTest` slice support |

Note: as in task 1's `springdoc` decision, the exact artifact names above (`spring-boot-starter-flyway`,
`testcontainers-postgresql` without the old `<SELF>` generic) are Spring Boot 4 / Testcontainers 2.x
specific — see issue #13, still open, for the OpenAPI/Swagger follow-up.

## Schema (V1–V3 Flyway migrations)

- **V1** — `courses` (UUID PK, slug, status, level, language, duration_weeks, syllabus_highlights as a
  native Postgres `TEXT[]`, timestamps) + `course_translations` (course_id FK, locale, title,
  description; unique on course+locale). Index on `courses.status` per `CLAUDE.md`'s "index course
  status" rule.
- **V2** — `articles` + `article_translations`, same shape as courses.
- **V3** — seeds the exact same 3 courses and 2 articles that previously lived in
  `CourseService`/`ArticleService`'s in-memory maps, so the public-site demo's content is unchanged
  after this migration — only where it lives changed.

Both `courses` and `articles` have a `status` column (`draft`/`published`) even though nothing
currently sets a course/article to `draft` — the public API only ever queries `status = 'published'`.
This is forward-looking for the CMS admin (issue #7), which will need to save drafts; it's a single
column with a check constraint, not speculative machinery, so it stays.

## Code changes

- `Course`/`CourseTranslation` and `Article`/`ArticleTranslation` JPA entities, each with a
  `@OneToMany` to its translations.
- `CourseRepository`/`ArticleRepository`: `JpaRepository` with two `LEFT JOIN FETCH` queries each
  (list-published, get-by-slug-and-published) to avoid N+1 queries against translations.
- `CourseService`/`ArticleService` rewritten to use the repositories instead of an in-memory map,
  mapping entity + translation into the **same DTOs as before** — the public API's JSON shape is
  unchanged.
- Both services hardcode reading the `"en"` translation (see the `TODO` referencing issue #8); there's
  no locale negotiation yet.
- `application.properties` split into base + `application-dev.properties` (Docker Compose enabled,
  `ddl-auto=validate`) + `application-prod.properties` (Docker Compose disabled, `DATABASE_URL`/
  `DATABASE_USERNAME`/`DATABASE_PASSWORD` required with no fallback, so a misconfigured deploy fails
  at startup instead of silently behaving like dev).
- `compose.yaml`: `postgres:17-alpine` with a dynamic host port (not hardcoded `5432:5432` — a fixed
  host port breaks Spring Boot's docker-compose port introspection on a machine where 5432 is already
  taken, which is exactly the kind of thing the reference project's own task 2 write-up flagged).

## Tests

- `CourseControllerTest` was changed from importing the real `CourseService` (which now needs a
  `CourseRepository` bean a `@WebMvcTest` slice won't provide) to `@MockitoBean`-mocking
  `CourseService` itself — the standard, correct pattern for a web-layer slice test, and a strictly
  better test than before (it no longer depends on real seed data's exact content).
- New `CourseRepositoryTest` (`@DataJpaTest` + Testcontainers): proves the Flyway migrations actually
  run and the seeded data round-trips through the JPA mappings exactly the way `CourseService`
  expects — list-published returns the 3 seeded courses in slug order with their translations
  attached, get-by-slug-and-published returns the right one, and an unknown slug returns empty.
- `BackendApplicationTests` now imports `TestcontainersConfiguration` so the full context (including
  the datasource) actually starts against a real Postgres container, not an in-memory fake.

## Verification performed

- `./mvnw test` — **7/7 pass**, including the Testcontainers-backed `CourseRepositoryTest`. Confirmed
  Flyway output: `Successfully applied 3 migrations to schema "public", now at version v3`.
- **Manually ran the dev workflow end-to-end**: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`
  with no Postgres running beforehand. Docker Compose auto-started a `postgres:17-alpine` container,
  Flyway migrated it, and `GET /api/v1/public/courses` returned the seeded catalog — confirmed via
  `curl` and `GET /actuator/health` reporting `UP`. This is the actual acceptance criterion for issue
  #11 (Docker Compose for local Postgres), not just "the dependency compiles."

### A real environment issue hit during that manual pass

The first `spring-boot:run -Dspring-boot.run.profiles=dev` attempt failed:
`database files are incompatible with server — initialized by PostgreSQL version 16, which is not
compatible with this version 17.11`. A stale `backend-postgres-1` container (and its anonymous
data volume) from an earlier attempt had been reused by `docker compose up`'s container-recreate
logic instead of getting a clean volume. `docker rm -f backend-postgres-1` and re-running fixed it.
This is an environment/Docker-state issue, not a bug in `compose.yaml` or the migrations — worth
noting here because it's a real failure mode a teammate could hit too: if `docker compose up` for
this project ever complains about an incompatible Postgres version, remove the stale container (not
just restart it) before assuming the config is wrong.

## Known limitations

- `trial_bookings` (and any contact-message table) are not created yet — see "Why courses/articles
  only" above and issue #6.
- `ddl-auto=validate` means Hibernate never writes schema; every structural change must go through a
  new Flyway migration (by design, per `CLAUDE.md`'s "keep migrations forward-only" rule) — worth
  calling out since it's easy to forget and reach for an entity change alone.
- Still English-only (`"en"` hardcoded) — issue #8.
- `spring.jpa.open-in-view` is left at its default (`true`), which Spring Boot itself warns about at
  startup. Not addressed here since this demo's read-only public endpoints don't hit the N+1-over-HTTP
  failure mode that flag exists to prevent; revisit if/when write-heavy authenticated endpoints
  (Phase 2+) make it relevant.

## Recommended next task

Issue #6 (persist trial bookings and contact messages) is now unblocked. Alternatively, issue #7
(CMS admin) could start once Phase 2 auth exists — but nothing blocks picking either #6, #8
(translations), #9 (SEO), or #12 (CI) next; #13 (OpenAPI) remains deferred pending a Boot 4-compatible
springdoc release.
