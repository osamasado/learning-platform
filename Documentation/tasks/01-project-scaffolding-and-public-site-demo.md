# Task 1: Project scaffolding and public-site demo (Phase 7 slice)

## What was done

Started this repository from nothing but a product requirements spec (`CLAUDE.md`). Set up a Spring
Boot backend and a React/TypeScript frontend, and implemented just enough of Phase 7 (Public Website)
to demo to a customer: a course catalog, news, a trial-booking form, and a contact form, all backed by
a real (if currently in-memory) API.

## Why this slice, and not the full plan

`CLAUDE.md` schedules the public website as Phase 7, after auth, courses/enrollment, scheduling,
assignments, and payments (Phases 1–6). Those phases were skipped here on purpose, at the project
owner's request, to get something demoable in front of a customer quickly. This means:

- The backend has **no database** — `CourseService` and `ArticleService` hold seed data in an
  in-memory `LinkedHashMap`, with `TODO` comments marking where real persistence belongs.
- There is **no authentication** anywhere in this slice — everything built is public by design.
- `trial-bookings` and `contact` endpoints validate and log the submission; they don't persist it or
  notify anyone yet.

Continuing the plan means going back to Phase 1 (PostgreSQL, Flyway, Docker Compose, CI) before the
rest of Phase 7 (CMS admin, translations, SEO) or any later phase can be built for real.

## Backend

Generated via Spring Initializr: Java 25, Spring Boot 4.1.2, Maven, with `web`, `validation`,
`lombok`, `actuator`, and the configuration-processor.

| Package | Purpose |
|---|---|
| `course` | `CourseController`, `CourseService` (in-memory seed), `CourseSummaryDto`/`CourseDetailDto` |
| `article` | Same shape as `course`, for public news/articles |
| `trial` | `TrialBookingController` — validates and logs a trial-lesson request |
| `contact` | `ContactController` — validates and logs a contact message |
| `common` | `ApiExceptionHandler` (RFC 7807 Problem Details for 404s and validation errors), `CorsConfig` (narrow CORS restricted to the frontend's dev origin) |

Routes implemented, matching `CLAUDE.md` §6 exactly:

```
GET  /api/v1/public/courses
GET  /api/v1/public/courses/{slug}
GET  /api/v1/public/articles
GET  /api/v1/public/articles/{slug}
POST /api/v1/public/trial-bookings
POST /api/v1/public/contact
```

`springdoc-openapi` (for Swagger UI, per `CLAUDE.md` §Phase 1 "Configure OpenAPI") was deliberately
**not** added yet: as of this task, springdoc's latest release (2.8.6) targets Spring Framework 6
(Spring Boot 3), and this project is on Spring Boot 4 / Spring Framework 7. Adding it now risked a
broken or silently non-functional integration. Revisit when Phase 1 is actually tackled, by which point
a compatible springdoc release should exist.

## Frontend

Generated via `npm create vite@latest -- --template react-ts`, then added `react-router-dom`.

- `src/api/` — a small typed fetch client (`client.ts`), one module per resource
  (`courses.ts`, `articles.ts`, `trialBookings.ts`, `contact.ts`), shared types (`types.ts`), and a
  `useFetch` hook that gives every page consistent loading/error/success state handling.
- `src/components/Layout.tsx` — header nav, footer, `<Outlet />` for routed pages.
- `src/components/RequestState.tsx` — shared `LoadingState`/`ErrorState`/`EmptyState` components.
- `src/pages/` — `HomePage`, `CoursesPage`, `CourseDetailPage`, `ArticlesPage`, `ArticleDetailPage`,
  `TrialBookingPage`, `ContactPage`.
- `src/index.css` — hand-written CSS (no UI framework): light/dark theme via
  `prefers-color-scheme` and a `data-theme` override, logical properties (`margin-inline`,
  `border-block-end`, etc.) so the layout doesn't need separate RTL rules later, visible focus
  outlines, and a `prefers-reduced-motion` override.

`VITE_API_BASE_URL` (see `.env.example`) points the frontend at the backend; defaults to
`http://localhost:8080/api/v1` for local dev.

## Verification performed

- `cd backend && ./mvnw test` — passes (3 `CourseController` tests: list, get-by-slug, 404 on unknown
  slug; plus the generated context-loads smoke test).
- `cd backend && ./mvnw package` — builds a runnable jar.
- `cd frontend && npm run build` — type-checks (`tsc -b`) and builds cleanly.
- `cd frontend && npm run lint` — no errors (two informational `oxlint` warnings about hook deps and
  an impure `Date` call, the latter fixed; the hook-deps one is expected given `useFetch`'s generic
  `deps` parameter).
- **Manual end-to-end pass in a real browser** (both dev servers running, Claude in Chrome driving the
  UI): loaded the home page, browsed the course catalog and a course detail page, read an article,
  and — critically — submitted both the trial-booking form and the contact form and watched them
  succeed against the live backend (`POST .../trial-bookings` → `201`, `POST .../contact` → `201`).

### A real bug caught during that manual pass

Both forms initially failed silently after a successful `201` response, showing "Something went
wrong" instead of the success state. Root cause: `event.currentTarget.reset()` was called *after* an
`await`, but React nulls a `SyntheticEvent`'s fields once the synchronous part of the handler returns
— so `event.currentTarget` was `null` by the time the code tried to call `.reset()` on it, throwing and
landing in the `catch` block. Fixed by capturing `event.currentTarget` into a local variable before the
`await` in both `TrialBookingPage` and `ContactPage`. This would **not** have been caught by
`tsc`/`oxlint`/unit tests — only by actually clicking through the form in a browser, which is why that
step is listed above as its own verification item, not assumed from the build passing.

## Known limitations

- In-memory data only; restarting the backend resets the catalog and articles.
- No auth, no database, no persistence of bookings/contact messages, no email/notification delivery.
- English only — no Arabic/German content or RTL verification yet.
- No automated frontend tests yet (only `tsc` type-checking and manual browser verification).

## Recommended next task

Set up the GitHub Project board and issues for the rest of Phase 7 (CMS admin, translations, SEO
metadata) and for returning to Phase 1 (PostgreSQL + Flyway + Docker Compose + CI), so the demo can
grow into the real product without redoing this slice's work.
