# Task 20: Student lesson access with availability modes (Phase 4, issue #48)

## What was done

### Student API (`/api/v1/student`)
- `GET /courses/{courseId}/lessons` lists the course's lessons the student may know about, each
  with `locked` and `lockReason`. Meeting links and content are never in the listing.
- `GET /lessons/{lessonId}` returns the lesson, its meeting link, and its content, but only when
  the lesson is unlocked.
- Both require an **active** enrollment in the lesson's course. `pending_payment` and `cancelled`
  enrollments, other students' courses, teachers, and anonymous callers are all rejected
  (403/401). Unknown course or lesson: 404.

### Availability rules (evaluated on every request, in `StudentLessonService`)
| Condition | Result |
|---|---|
| Lesson is a draft | invisible: 404, absent from the listing |
| Lesson is cancelled | listed, locked (`cancelled`), never served |
| `always` | open once published |
| `scheduled` | open once `startsAt` has passed; locked (`not_started`) before; locked (`no_start_time`) when no start time is set |
| `sequential` | the first visible lesson is open; later ones need the previous visible (non-cancelled) lesson to be `completed`, else locked (`previous_lesson_incomplete`) |

A locked lesson requested directly returns `403` Problem Details (type `lesson-locked`) with a
`reason` property, so direct API calls cannot bypass the UI (CLAUDE.md section 9).

### How sequential unlocking ties into Phase 5
The sequential rule is deliberately an **interim** rule: "previous lesson has status `completed`".
Phase 5 introduces per-student `lesson_progress` and `required-to-unlock` assignments; the only
code that changes is `StudentLessonService.previousLessonSatisfied`, which will check the student's
own progress and required assignments instead of the lesson's class-wide status. No grading is
implemented here.

## Verification
- `./mvnw test`: 120/120 pass (10 new in `StudentLessonControllerTest`): unlocked access with
  content and meeting link, other student / unpaid / cancelled enrollment rejected, anonymous 401
  and teacher 403, drafts invisible, scheduled (future, past, no start time), sequential unlock
  after the previous lesson completes, cancelled lessons locked, listing exposes no meeting links
  or content, 404s.
- Frontend not touched.

## Known limitations
- No API yet lets a teacher or admin mark a lesson `completed` (the update endpoint only sets
  `draft`/`published`), so with the default `sequential` mode every lesson after the first stays
  locked until that exists (completion by lesson workflow or Phase 5 progress). Lessons can be set
  to `always` or `scheduled` in the meantime.
- Availability uses the server clock (`Instant.now()`); timezone-boundary tests belong with the
  calendar work.
- No frontend student UI yet.

## Recommended next task
#49 calendar views, or a small follow-up deciding how a lesson becomes `completed`.
