# Task 16: Enrollment lifecycle (issue #37)

## What was done

- `enrollments` table (`V9__create_enrollments.sql`) — course ID, student ID, status, enrollment/
  activation timestamps. `ON DELETE RESTRICT` on both FKs (not cascading), since an enrollment is a
  business record with independent historical value once payments/grades attach to it in later
  phases, unlike `course_teachers`' pure assignment rows — per CLAUDE.md §5.
- A partial unique index on `(course_id, student_id) WHERE status <> 'cancelled'` allows a student to
  re-enroll in a course after a prior enrollment there was cancelled, while still blocking a second
  concurrent active/pending enrollment.
- **Decision on activation** (flagged as open in the issue body): real activation is tied to a
  verified payment webhook in Phase 6, which doesn't exist yet. Rather than modeling a fake payment
  flow, enrollments are created in an explicit `pending_payment` status, and
  `POST /api/v1/admin/enrollments/{id}/activate` is an admin override that stands in for the webhook
  until Phase 6 replaces it with the real thing.
- `/api/v1/admin/enrollments` — list (optional `?courseId=`/`?studentId=` filter), get by id, create
  (`POST` with `{courseId, studentId}`), activate (`POST /{id}/activate`), cancel
  (`POST /{id}/cancel`). Enforced to `ROLE_ADMIN` by #26's existing `/admin/**` rule.
- Creating validates the target user actually has `role=student` (`400` otherwise) and rejects a
  duplicate active/pending enrollment (`400`), matching #34/#35/#36's existing duplicate-handling
  convention. Activating a cancelled or already-active enrollment is rejected (`400`); cancelling an
  already-cancelled enrollment is rejected (`400`).

## Verification performed

- `./mvnw test` — 100/100 pass (8 new in `AdminEnrollmentControllerTest`):
  - Create persists `pending_payment` with no `activatedAt`.
  - Enrolling a non-student-role user is rejected with `400`.
  - Enrolling the same student in the same course twice (while active/pending) is rejected with
    `400`.
  - Enrolling in an unknown course returns `404`.
  - Activate → re-activate rejected → cancel → re-activate rejected.
  - A cancelled enrollment allows the same student to re-enroll in the same course.
  - List filters correctly by `courseId` and by `studentId`.
  - A non-admin role is rejected with `403`.

## Known limitations

- No student-facing `GET /student/courses` or `/student/courses/{courseId}/progress` yet — not
  needed until a `/student/**` endpoint exists to ask "is this enrollment mine and active" (Phase
  4+), per CLAUDE.md §6.
- No real payment integration; `activate` is an explicit admin override, to be replaced by Phase 6's
  verified webhook handler.

## Recommended next task

#38 (invitation flow) is the remaining Phase 3 issue; #39 (admin/teacher UI foundations) can start
once #34-#38 all exist in usable form.
