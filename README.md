# Learning Platform

An online language-learning platform: course catalog, live lessons, assignments with auto-grading,
payments, and a public marketing site — for students, teachers, and admins.

> Full requirements are tracked in [`CLAUDE.md`](./CLAUDE.md). See [`Documentation/`](./Documentation)
> for the project overview, architecture notes, and a per-task log of what was built and why.

## Current status

This repository currently implements a **demo slice of Phase 7 (Public Website)**: a public marketing
site (course catalog, news, trial booking, contact) backed by a minimal API with in-memory seed data.
Authentication, persistence, payments, scheduling, and the full CMS are not built yet — see
[`Documentation/00-project-overview.md`](./Documentation/00-project-overview.md) for the full roadmap
and what's intentionally out of scope for now.

## Tech stack

- **Backend:** Java 25, Spring Boot 4, Maven
- **Frontend:** React 19, TypeScript, Vite
- **Planned:** PostgreSQL + Flyway, Docker Compose (see `CLAUDE.md` Phase 1)

## Running locally

### Backend

```bash
cd backend
./mvnw spring-boot:run
```

Starts on `http://localhost:8080`. Health check: `GET /actuator/health`.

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
cd backend && ./mvnw test
cd frontend && npm run build   # type-checks; no test suite yet
```

## Project structure

```
backend/         Spring Boot REST API
frontend/         React + TypeScript single-page app
Documentation/    Project overview, architecture notes, per-task write-ups
CLAUDE.md         Full product requirements specification
```
