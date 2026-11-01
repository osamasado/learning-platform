# Task 3: Persist trial bookings and contact messages (issue #6)

## What was done

`TrialBookingController` and `ContactController` previously only validated and logged submissions
(see task 1). They now:

- **Trial bookings**: validate that `interestedCourseSlug` is a real, published course (400 if not),
  persist a row to the new `trial_bookings` table, and enqueue a `pending` row in a new `notifications`
  table.
- **Contact messages**: enqueue a `pending` notification with the sender's details and message.

Nothing sends an actual email yet — that's Phase 8 (see "Known limitations" below) — but staff-facing
submissions are now durable and auditable instead of living only in application logs.

## Why there's a `trial_bookings` table but no `contact_messages` table

`CLAUDE.md`'s data model lists `trial_bookings` explicitly, alongside a generic `notifications` table.
It does **not** list a dedicated table for contact-form submissions. A contact message's only job is
to reach staff — which the `notifications` table (itself already in the data model) covers on its
own. Adding a second, overlapping table for contact messages specifically would be schema nobody
asked for; instead, `ContactService` enqueues a notification whose `body` contains the sender's name,
email, and message, and whose `reply_to_email` lets staff reply. If a future requirement needs contact
messages queryable independent of whether they were "sent" as notifications (e.g. a support inbox UI),
that's a new, explicit requirement — not something to pre-build here.

## Schema (V4 migration)

- **`trial_bookings`**: UUID PK, `course_id` FK to `courses` (`NOT NULL` — a booking must reference a
  real course), `full_name`, `email`, `message` (nullable), `status` (`new`/`contacted`/`converted`/
  `cancelled`, defaults to `new`), `created_at`. Indexed on `status`.
- **`notifications`**: UUID PK, `type` (`trial_booking`/`contact_message`), `recipient` (currently
  always `'staff'`), `reply_to_email`, `subject`, `body`, `status` (`pending`/`sent`/`failed`,
  defaults to `pending`), `created_at`, `sent_at` (nullable). Indexed on `status` — this is the
  **"Pending notifications"** index `CLAUDE.md`'s Database Rules section calls for explicitly.

## Code changes

- `TrialBookingService` (new): looks up the course by slug (reusing `CourseRepository`, with a new
  `findBySlugAndStatus` derived-query method alongside the existing translation-fetching one), throws
  a new `InvalidRequestException` if it doesn't resolve to a published course, then saves the booking
  and enqueues a notification — all in one `@Transactional` method, so a booking is never saved
  without its notification (or vice versa).
- `InvalidRequestException` (new, in `common`): for "well-formed request, but refers to something
  that doesn't exist" — distinct from the existing `NoSuchElementException` handling (404, for when
  the *URL* points at a missing resource) because this is a problem with the *request body*, so it
  maps to 400. Handled in `ApiExceptionHandler` alongside the existing cases.
- `NotificationService`/`NotificationRepository`/`Notification` (new `notification` package): a small,
  shared `enqueue(type, replyToEmail, subject, body)` used by both `TrialBookingService` and the new
  `ContactService`.
- `ContactService` (new): builds the notification body from the contact form fields.
- `TrialBookingController`/`ContactController`: now just `@Valid` the request and delegate to the
  service; the old `Logger` calls are gone (superseded by the real persistence).

## Tests

- `TrialBookingServiceTest` (`@SpringBootTest` + Testcontainers + `@Transactional` for isolation and to
  keep the `Course` lazy proxy's session open for assertions): booking a real course slug persists a
  `trial_bookings` row *and* a pending notification; an unknown slug throws `InvalidRequestException`
  before anything is written; omitting the optional message stores `null`, not an empty string.
- `ContactServiceTest` (same setup): submitting a contact message enqueues a pending notification
  whose body contains the submitted text.

## Verification performed

- `./mvnw test` — **11/11 pass** (7 from before + 1 contact + 3 trial-booking).
- **Manual end-to-end against the real dev stack**: started the backend with
  `-Dspring-boot.run.profiles=dev` (Docker Compose Postgres), then with `curl`:
  - A trial booking for a real slug (`arabic-for-beginners`) → `201`.
  - A trial booking for a made-up slug → `400` with the expected Problem Detail body.
  - A contact submission → `201`.
  - Then queried the running container directly with `psql` and confirmed the actual rows: one
    `trial_bookings` row (`Jane Tester`, `new`, correctly joined back to `arabic-for-beginners`) and
    two `notifications` rows (`trial_booking` and `contact_message`, both `pending`, with the right
    `reply_to_email`). This is the real acceptance criterion for "persist" — not just a 201 response.

## Known limitations

- **No email is actually sent.** `notifications` rows just sit at `status = 'pending'` forever right
  now. The Phase 8 worker that sends them (and marks `sent`/`failed`, with retry/dedup) doesn't exist
  yet — that's explicitly out of scope for issue #6 per `CLAUDE.md`'s instruction not to invent SMTP
  credentials.
- Neither endpoint is rate-limited yet (`CLAUDE.md` §7 calls for this on booking/contact endpoints) —
  tracked under issue #9.
- No admin UI to view/action trial bookings or notifications — that's issue #7's territory.

## Recommended next task

Issue #12 (CI) would start catching regressions automatically on every push; issue #8 (translations)
or #9 (SEO/rate-limiting) are the other logical next steps on the Phase 7 side.
