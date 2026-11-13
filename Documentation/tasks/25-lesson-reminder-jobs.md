# Task 25: Scheduled lesson reminder jobs (Phase 4, issue #53)

## What was done

### Reminder job (`reminder` package)
- `LessonReminderScheduler`: a Spring `@Scheduled` timer (every `app.reminders.poll-interval-ms`, default
  60 s, first run after one interval). It only calls the service with the current instant from an injected
  `Clock` and logs failures; an exception never stops the schedule. Switch it off with
  `app.reminders.enabled=false`.
- `LessonReminderService.sendDueReminders(Instant now)`: finds **published** lessons that start after `now`
  and no later than `now + lead time` (`app.reminders.lead-time-minutes`, default 1440 = 24 h) and enqueues
  a `lesson_reminder` notification for each **assigned teacher** and each **actively enrolled student**
  (pending-payment and other statuses are skipped). The body has the title, course, start time (UTC), and
  the meeting link when there is one.
- `now` is a method parameter, so tests control the clock exactly; the scheduler passes `Clock.systemUTC()`.
- New query `LessonRepository.findPublishedStartingBetween`, new `NotificationType.LESSON_REMINDER`, and
  a `Clock` bean (`ReminderConfig`, which also enables scheduling).

### Deduplication, cancellations, reschedules
- Dedup key: `reminder:<lessonId>:<start epoch seconds>:<recipient email>` through the existing
  `NotificationService.enqueueOnce` (unique partial index on `dedup_key`). So a reminder is created once
  per lesson, start time, and recipient, across repeated runs, restarts, and several instances.
- Cancelled and draft lessons are never selected. Each lesson is re-read inside its own transaction, so a
  lesson cancelled or moved after the scan is skipped.
- A lesson moved to a new time has a new key, so it gets a fresh reminder for the new time. A makeup is a
  new lesson and is reminded on its own schedule.
- Each lesson runs in its own transaction: one failure is logged and the others still get their reminders.
- Time zones: the window is compared as instants, so DST changes cannot shift it. Tests cover Berlin's
  spring-forward day (a same-wall-clock "tomorrow" is only 23 real hours away).

### Configuration
| Property | Default | Meaning |
|---|---|---|
| `app.reminders.enabled` | `true` | run the background job |
| `app.reminders.poll-interval-ms` | `60000` | time between runs |
| `app.reminders.lead-time-minutes` | `1440` | how far ahead a lesson is reminded |

The test config (`src/test/resources/config/application.properties`) turns the timer off so it cannot
run in the background of other tests.

## Verification
- `./mvnw test`: 174/174 pass (7 new in `LessonReminderServiceTest`): recipients (teacher + active
  students only), no duplicates over repeated runs, cancelled/draft lessons skipped, cancelled between scan
  and send, rescheduled lesson reminded again for the new time only, window edges (now, now + 1 s,
  exactly 24 h, 24 h + 1 s), and the DST boundary.
- The scheduler timer itself is not tested (it is a thin call); no real clock waits in tests.

## Known limitations
- **Notifications stay `pending`**: there is no delivery worker or SMTP yet, so no email is actually sent
  (TODO Phase 8; reminder text is an English placeholder until localized templates exist).
- The five-minute Zoom reminder is Phase 8 and not covered here; this is the single "starts within 24 h"
  reminder.
- Multi-instance safety relies on the unique index: two instances racing on the same lesson can make one
  of them fail that lesson's transaction (logged), and the next run finds it already done.
- The failed-Zoom-meeting re-sync mentioned in #52 is not part of this job and is still open.
- A student enrolling after the reminder was sent still gets one on the next run while the lesson is in
  the window; a student who was removed keeps the reminder already queued.
- Frontend not touched.

## Recommended next task
Phase 4 is complete. Review the phase, then start Phase 5 (assignments and progress), which also sets the
lesson `completed` status that strict unlocking needs.
