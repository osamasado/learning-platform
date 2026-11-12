# Task 19: Lesson schema and CRUD (Phase 4, slice 1)

## What was done

### Database (`V10__create_lessons.sql`)
- `lessons`: course (RESTRICT), title, description, `sequence_number`, `starts_at`/`ends_at`,
  `meeting_url`, `status` (`draft|published|cancelled|completed`), `availability_mode`
  (`sequential|scheduled|always`), `replaces_lesson_id` (self-reference, reserved for the makeup
  workflow), optimistic-locking `version`, timestamps. Check constraints cover status, mode,
  positive sequence number, and `ends_at > starts_at`.
- A **partial unique index** on `(course_id, sequence_number) WHERE status <> 'cancelled'`: a
  cancelled lesson gives up its slot so its makeup can reuse the sequence number.
- Indexes on `course_id` and `starts_at` (calendar views / today's lessons).
- `lesson_contents`: cascades from the lesson (no independent historical value), content type
  (`text|video|audio|document|link`), `body_text` / `resource_url` with a check that text rows have
  a body and every other type has a URL, `sort_order`.

### Backend (`lesson` package)
- Entities `Lesson` / `LessonContent`, repositories, `LessonService` (shared data rules),
  `LessonAccess` (teacher ownership checks), DTOs and validated request records.
- **Teacher API** (`/api/v1/teacher`): `GET|POST /courses/{courseId}/lessons`,
  `GET|PATCH|DELETE /lessons/{lessonId}`, `GET|POST /lessons/{lessonId}/content`,
  `PATCH|DELETE /lessons/{lessonId}/content/{contentId}`. Every route first checks the teacher is
  assigned to the course (via `course_teachers`): unknown lesson is 404, unassigned is 403.
- **Admin API** (`/api/v1/admin/lessons`): same operations, no assignment check
  (`GET|POST ?courseId=`, `/{lessonId}`, `/{lessonId}/content[/{contentId}]`).

### Rules enforced
- `endsAt` must be after `startsAt`; meeting and resource URLs must be `https`.
- Sequence numbers are unique per course among non-cancelled lessons.
- Status can only be set to `draft` or `published` through the API; cancellation is a later slice.
- Only draft lessons can be deleted; cancelled/completed lessons cannot be edited.
- Content payload must match its type (text needs a body, everything else a URL).

## Verification
- `./mvnw test`: 110/110 pass (8 new in `LessonControllerTest`): full teacher CRUD flow,
  unassigned teacher rejected on every route, anonymous 401 / student 403, admin content CRUD with
  ordering, validation failures, payload-per-type rules, cancelled lessons freeing their sequence
  slot, unknown ids returning 404.
- Frontend was not touched in this slice.

## Known limitations
- No student-facing lesson access or availability enforcement yet (next slice).
- No cancellation/makeup workflow or audit rows yet; `replaces_lesson_id` is unused.
- No calendar endpoints, media uploads, Zoom adapter, or reminders yet.
- The sequence-number uniqueness check is also backed by the DB index, but a concurrent race
  would surface as a 500 rather than the friendly 400.
- PATCH cannot clear an optional field (null means "leave unchanged").
- No frontend UI for lessons; the teacher dashboard sections are still empty states.

## Recommended next task
Slice 2: student lesson access with availability modes (strict unlocking depends on it).
