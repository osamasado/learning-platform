# Learning Platform — Project Overview

## What this is

An online language-learning platform connecting students, teachers, and admins around live,
scheduled lessons — plus a public marketing site to attract new students. Students browse a course
catalog, enroll and pay, attend scheduled lessons (via Zoom), complete graded assignments, and track
their progress. Teachers run the courses they're assigned to: scheduling lessons, authoring content
and assignments, and grading. Admins manage the whole operation: users, courses, enrollments,
payments, and the public site's content.

The product spec (`CLAUDE.md` at the repo root) targets Arabic (RTL), English, and German users, with
GDPR/EU compliance and WCAG 2.2 AA accessibility as hard requirements throughout.

## Who uses it

| Role | What they do |
|---|---|
| **Visitor** (not logged in) | Browses the public course catalog and news, books a free trial lesson, sends a contact message |
| **Student** | Enrolls and pays for courses, attends lessons, completes assignments, tracks progress, views payment history |
| **Teacher** | Manages lessons and content for assigned courses, authors assignments, grades submissions |
| **Admin** | Manages users, courses, teacher assignments, enrollments, payments, trial bookings, and public-site articles |

## Core domain concepts

- **Course** — a language course with teachers assigned to it, lessons, and translated metadata.
- **Enrollment** — a student's relationship to a course; becomes active once payment is verified.
- **Lesson** — a scheduled session (with a Zoom meeting URL) belonging to a course, with ordered
  content and an availability mode; can be cancelled or replaced by a makeup lesson.
- **Assignment** — attached to a lesson, made of auto-graded and/or manually graded questions; can be
  required to unlock the next lesson, and may allow multiple attempts.
- **Attempt** — a student's submission of an assignment, scored and optionally given teacher feedback.
- **Payment** — tied to an enrollment; a provider webhook (verified and idempotent) is what actually
  activates the enrollment, never the checkout redirect alone.
- **Article / Trial booking** — public-site content and lead capture, independent of the course domain.

## How it's built

- **Backend:** Java 25, Spring Boot 4, Maven. REST API under `/api/v1`, split into `public`, `auth`,
  `admin`, `teacher`, and `student` areas (see `CLAUDE.md` §6 for the full route list). Errors are
  returned as RFC 7807 Problem Details.
- **Frontend:** React 19 + TypeScript, built with Vite.
- **Database:** PostgreSQL via Spring Data JPA, with Flyway-managed migrations; Docker Compose starts
  Postgres automatically for local dev (see `backend/compose.yaml`).
- **Code analysis:** self-hosted SonarQube (see `sonarqube/compose.yaml`) — self-hosted rather than
  SonarCloud because this repo is private and SonarCloud's free tier requires public repos.
- **Planned, not yet built:** everything in Phases 3–6 and most of Phase 8 (Phase 2 is done — see
  Roadmap below).

## Roadmap (from `CLAUDE.md` §10)

| Phase | Scope | Status |
|---|---|---|
| 0 | Repository audit | Done — no starter code existed; this repo was scaffolded from scratch |
| 1 | Foundation (DB, migrations, CI, error handling) | In progress — PostgreSQL + Flyway + Docker Compose and CI (issue #12) done |
| 2 | Authentication and authorization | Done — SecurityConfig/User foundation (#21), login/logout (#22), `/me` (#25), activation (#23), password reset (#24), and route-level RBAC (#26) all done; #27 (security tests) closed as covered by existing tests, since its remaining criteria need Phase 3/4 domain data that doesn't exist yet |
| 3 | Courses, users, enrollment | Done — admin CRUD for teacher/student profiles (#34), courses (#35), teacher-course assignment (#36), enrollment lifecycle (#37), invitation flow (#38), and admin/teacher UI foundations (#39) all done |
| 4 | Scheduling and content (lessons, Zoom, makeup) | Not started |
| 5 | Assignments and progress | Not started |
| 6 | Payments | Not started |
| **7** | **Public website and CMS** | **In progress — demo slice built, see below** |
| 8 | Notifications and production readiness | Not started |

### Why Phase 7 first

The plan in `CLAUDE.md` runs Phases 0–6 before the public site. For this repository, Phase 7 was
pulled forward on purpose: a public marketing site is the fastest way to put something real in front
of the customer for a demo, and it has no dependency on auth, payments, or persistence to be
meaningful. Phases 0–6 still need to happen before this becomes a real product — see "What's
deliberately not done yet" below.

## What's built so far (Phase 7 demo slice)

- Public course catalog (`GET /api/v1/public/courses`, `GET /api/v1/public/courses/{slug}`)
- Public news/articles (`GET /api/v1/public/articles`, `GET /api/v1/public/articles/{slug}`)
- Trial lesson booking (`POST /api/v1/public/trial-bookings`)
- Contact form (`POST /api/v1/public/contact`)
- A responsive React/TypeScript site consuming all of the above, with light/dark theme support,
  accessible forms, and loading/empty/error/success states throughout.
- **PostgreSQL + Flyway persistence** for courses and articles (replacing the original in-memory seed
  data), with Docker Compose starting Postgres automatically for local dev.
- **Trial bookings and contact messages are persisted** (not just logged), each enqueuing a pending
  staff notification.

Each of these is written up individually in `Documentation/tasks/`.

## What's deliberately not done yet

- **Login exists (#22), but there's no one to log in as yet.** No seed/admin account exists, and
  `/me`/role-based access/activation (#23, #25, #26) aren't built — so there's no real way to exercise
  authenticated endpoints end-to-end yet; every endpoint reachable today is still the genuinely-public
  Phase 7 demo API.
- **No CMS admin UI.** Articles and courses can't be edited through the product — only through Flyway
  migrations.
- **Email delivery is built but unverified against a real mail server.** Trial bookings, contact
  messages and lesson events are queued in the `notifications` table, and a worker (`NotificationDeliveryService`,
  issue #101) sends the `pending` rows. By default (`app.notifications.sender=log`) it only logs them. Admins
  manage the SMTP server, addresses, delivery options and the email texts (en/ar/de) on the Settings page
  (issue #103); the SMTP path has only been exercised against a local Mailpit, never a real SMTP server. Password
  reset and account activation do not queue any email yet (their tokens are issued but not sent). The worker
  assumes a single application instance.
- **No Arabic/German translations yet** — the demo is English-only; the `course_translations`/
  `article_translations` tables exist and are populated, but the service layer hardcodes reading the
  `"en"` row only (issue #8).

None of this is an oversight; it's the cost of building a demo-able public site before the foundation
phases. Continuing past the demo means finishing the rest of Phase 1 and moving into Phase 2+ before
Phase 7 can be finished for real (CMS administration, SEO metadata, translations).
