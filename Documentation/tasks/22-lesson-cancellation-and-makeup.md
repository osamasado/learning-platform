# Task 22: Lesson cancellation and makeup workflows with audit rows (Phase 4, issue #50)

## What was done

### Database (`V11__create_audit_events_and_lesson_cancellation.sql`)
- **`audit_events`**: append-only audit table (actor, action, entity type/id, plain-text detail,
  timestamp). Generic so later phases (role changes, payments/refunds, grades, enrollment changes)
  reuse it; `detail` is text, not JSONB, per the database rules. The actor FK is `RESTRICT` so
  history outlives account changes.
- `lessons.cancelled_at` and `lessons.cancellation_reason`.
- `notifications.dedup_key` with a partial unique index: a notification with a dedup key exists at
  most once; existing rows (trial bookings, contact messages) have no key and are unaffected.

### Backend
- **Cancel**: `POST /api/v1/teacher/lessons/{id}/cancel` (assigned teachers) and
  `POST /api/v1/admin/lessons/{id}/cancel`, body `{ "reason": "..." }` (required). Only a
  `published` lesson can be cancelled: a draft was never visible (delete it instead), completed and
  already-cancelled lessons are rejected (400).
- **Makeup**: `POST .../lessons/{id}/makeup` with `startsAt`/`endsAt` (optional `title`,
  `meetingUrl`). The original must be cancelled, may have only one live makeup, and the makeup must
  start in the future and end after it starts. The makeup is created `published`, **reuses the
  original's sequence number** (a cancelled lesson frees its slot), keeps its availability mode, is
  linked through `replaces_lesson_id`, and copies the original's content.
- **Audit**: every cancellation (`lesson.cancelled`) and makeup (`lesson.makeup_scheduled`) writes
  an audit row with the acting user, in the same transaction as the change.
- **Notifications**: each *actively enrolled* student gets a `lesson_cancelled` /
  `lesson_makeup_scheduled` notification via `NotificationService.enqueueOnce`, keyed
  `cancelled:{lessonId}:{email}` / `makeup:{makeupId}:{email}` so repeats are no-ops. Students with
  `pending_payment` or `cancelled` enrollments are not notified.
- Students already see a cancelled lesson as locked (`cancelled`) and the makeup as a normal
  published lesson (#48); `LessonDto` now exposes `cancelledAt` and `cancellationReason`.

## Verification
- `./mvnw test`: 136/136 pass (8 new in `LessonWorkflowControllerTest`): teacher cancels with
  audit row and notifications only for active students, cancelling twice fails without duplicating
  audit or notifications, dedup key prevents duplicate rows, invalid states and a blank reason are
  rejected, unassigned teacher / student / anonymous are refused and nothing changes, makeup reuses
  the sequence number and copies content and is audited and notified, invalid makeups are rejected,
  a student's listing shows the cancelled lesson locked and the makeup open.
- Frontend not touched.

## Known limitations
- Notifications are English placeholders that stay `pending`: localized templates and the delivery
  worker are Phase 8 (`NotificationService.enqueueOnce` carries the TODO).
- Teachers are not notified (only students); there is no reschedule action (cancel + makeup is the
  supported path) and no way to undo a cancellation.
- The dedup check is "exists, then insert"; the unique index is the final guard, so a true
  concurrent race would surface as a constraint error rather than a silent skip.
- No audit read API or UI yet; rows can be inspected in the database.
- No frontend for cancelling or scheduling makeups yet.

## Recommended next task
#51 private media uploads with short-lived signed URLs.
