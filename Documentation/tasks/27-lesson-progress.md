# Task 27: Lesson progress and completion (Phase 5, issue #62)

## What was done

### Schema (migration `V15__create_lesson_progress.sql`)
- `lesson_progress`: enrollment, lesson, `status` (`in_progress` / `completed`), `opened_at`,
  `completed_at`, timestamps. Unique per (enrollment, lesson); a check keeps `status = completed` and
  `completed_at` in step. Parents use `RESTRICT` because progress is historical student data.
- A student with no row has "not started" the lesson. Rows are created when the lesson is first opened.

### Behavior (`progress` package plus `StudentLessonService`)
- **Opening** an unlocked lesson (`GET /student/lessons/{id}`) records `in_progress` once. Opening again
  keeps the original time. The row is created with `INSERT ... ON CONFLICT DO NOTHING`, so two
  simultaneous first opens cannot fail on the unique constraint.
- **Completing** (`POST /student/lessons/{id}/complete`, CSRF required) marks the lesson `completed` and
  returns `{lessonId, status, openedAt, completedAt}`. It works without opening first and is idempotent:
  the first completion time is kept.
- The same checks as opening apply: active enrollment (403), draft or unknown lesson (404), and the
  availability rules (403 with the lock reason). A locked, cancelled, or not-yet-started lesson cannot be
  completed. Teachers and anonymous users are rejected by the existing URL security.
- The course lesson listing now shows each lesson's `progressStatus` (`not_started`, `in_progress`,
  `completed`) for that student.
- **Sequential unlocking now uses the student's own progress**: a sequential lesson unlocks when this
  student has completed the previous visible lesson. This replaces the interim rule from #48, which
  looked at the lesson's own `status`. A lesson marked `completed` by staff no longer unlocks anything
  by itself, and one student completing a lesson never unlocks it for another.
- Progress belongs to the enrollment: after an enrollment is cancelled and the student re-enrolled, the
  old progress no longer counts. Media access checks (signed URLs for lesson files) use the same rule.

## Verification
- `./mvnw test`: 194/194 pass (8 new in `LessonProgressControllerTest`; one existing sequential test in
  `StudentLessonControllerTest` now completes the lesson through the endpoint instead of setting the lesson
  status): opening and listing states, idempotent opening and completion, per-student unlocking, staff
  `completed` status no longer unlocking, locked/cancelled/not-started/draft/unknown lessons, active
  enrollment required (unpaid, stranger, teacher, anonymous), CSRF required, and re-enrollment.

## Known limitations
- **Required assignments are not part of unlocking yet**; that is #67 (strict unlocking).
- The lesson's own `status = completed` (set by staff) is no longer used for student unlocking and
  nothing sets it automatically; it only marks the lesson itself.
- There is no way to undo a completion, and no teacher or admin view of student progress yet (#67).
- Opening is recorded by the lesson detail endpoint only; there is no time-spent tracking.
- Frontend not touched.

## Recommended next task
#63 student assignment attempts and answers.
