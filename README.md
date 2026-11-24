# Learning Platform

[![CI](https://github.com/osamasado/learning-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/osamasado/learning-platform/actions/workflows/ci.yml)

An online language-learning platform: course catalog, live lessons, assignments with auto-grading,
payments, and a public marketing site — for students, teachers, and admins.

> Full requirements are tracked in [`CLAUDE.md`](./CLAUDE.md). See [`Documentation/`](./Documentation)
> for the project overview, architecture notes, and a per-task log of what was built and why.

## Current status

This repository currently implements a **demo slice of Phase 7 (Public Website)** on top of a real
PostgreSQL + Flyway foundation: a public marketing site (course catalog, news, trial booking, contact)
backed by a REST API with persisted seed data. Authentication, payments, scheduling, and the full CMS
are not built yet — see [`Documentation/00-project-overview.md`](./Documentation/00-project-overview.md)
for the full roadmap and what's intentionally out of scope for now.

## Tech stack

- **Backend:** Java 25, Spring Boot 4, Maven
- **Frontend:** React 19, TypeScript, Vite
- **Database:** PostgreSQL + Flyway, via Docker Compose for local dev

## Running locally

### Backend

Requires Docker running locally (Docker Compose auto-starts Postgres for you).

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Starts on `http://localhost:8080`. Health check: `GET /actuator/health`.

API documentation (springdoc): Swagger UI at `http://localhost:8080/swagger-ui.html`, OpenAPI JSON at
`/v3/api-docs`. Both are switched off in the `prod` profile.

Notifications (trial requests, contact messages, lesson cancellations, makeups and reminders) are queued in the
`notifications` table and sent by a background worker every 30 seconds. Locally it only logs each message
(`app.notifications.sender=log`); nothing is emailed.

Admins configure email in the portal under **Settings** (`/admin/settings`): the SMTP server, the sender and staff
addresses, how delivery behaves, which notification types are sent, and the subject and text of each email in
English, Arabic and German (with placeholders such as `{{fullName}}`), plus a "send test email" button. Saved
values replace the property defaults below, take effect without a restart, and are recorded in the audit table.
The SMTP password is stored encrypted (AES-256-GCM) and is never returned by the API; it needs
`APP_SETTINGS_ENCRYPTION_KEY` (32 random bytes, base64; the `dev` profile has a throwaway key, the `prod` profile
requires one). Without any saved settings the properties apply: `app.notifications.sender`, `staff-address`,
`from-address`, `from-name` and `spring.mail.*` (in `prod` from `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`,
`SMTP_PASSWORD`, `APP_NOTIFICATIONS_FROM_ADDRESS`, `APP_NOTIFICATIONS_STAFF_ADDRESS`, all optional). While SMTP is
selected but not configured, notifications simply stay pending.

To try real SMTP locally without sending anything to the outside, run a mail catcher such as Mailpit
(`docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit`), set host `localhost` and port `1025` on
the Settings page, and read the mails at `http://localhost:8025`.

With the `dev` profile the first start also creates sample data (see `DevDataSeeder`): log in with
`admin@learning.test`, `teacher@learning.test`, `student@learning.test` or `student2@learning.test`.
The password is `app.dev-seed.password` in `backend/src/main/resources/application-dev.properties`
(a throwaway value for the local dev database only). The student and teacher are enrolled/assigned to
one small course ("German A1 (dev sample)") with three lessons and a quiz. The seed never runs without
the `dev` profile.

### Frontend

```bash
cd frontend
cp .env.example .env.local
npm install
npm run dev
```

Starts on `http://localhost:5173` and calls the backend at the URL in `.env.local`
(`VITE_API_BASE_URL`, defaults to `http://localhost:8080/api/v1`).

### Tests

```bash
cd backend && ./mvnw test       # also requires Docker (Testcontainers)
cd frontend && npm test         # Vitest + Testing Library (jsdom)
cd frontend && npm run test:coverage   # also writes frontend/coverage/lcov.info for SonarQube
cd frontend && npm run build    # type-checks (tests are type-checked too)
```

### Code analysis (SonarQube)

Self-hosted, since this repo is private and SonarCloud's free plan requires public repos. See
[`Documentation/tasks/04-self-hosted-sonarqube.md`](./Documentation/tasks/04-self-hosted-sonarqube.md)
for the one-time setup and how to run a scan.

```bash
cd sonarqube && docker compose up -d   # http://localhost:9000
```

## Project structure

```
backend/         Spring Boot REST API
frontend/         React + TypeScript single-page app
sonarqube/        Self-hosted SonarQube Docker Compose setup
Documentation/    Project overview, architecture notes, per-task write-ups
CLAUDE.md         Full product requirements specification
```
