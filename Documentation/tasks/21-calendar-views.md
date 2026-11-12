# Task 21: Calendar views for admin and teacher (Phase 4, issue #49)

## What was done

### Backend
- `GET /api/v1/admin/lessons/calendar?from=&to=[&courseId=]`: scheduled lessons across all
  courses, optionally for one course.
- `GET /api/v1/teacher/lessons?from=&to=`: scheduled lessons of the **assigned courses only**.
  Ownership is part of the query (`course_id IN (SELECT ... FROM course_teachers WHERE teacher_id = ?)`),
  so another teacher's lessons cannot be returned.
- `GET /api/v1/teacher/courses`: the courses the teacher is assigned to, title localized to the
  teacher's locale (falls back to `en`, then any translation, then the slug).
- Entries carry id, course id/slug, title, sequence number, start/end, and status. Drafts and
  cancelled lessons are included so staff see them; they are labelled in the UI.

### Timezone-boundary handling
- `from`/`to` are absolute UTC instants forming a half-open interval `[from, to)`: a lesson starting
  exactly at `from` is included, one starting exactly at `to` is not. The server never guesses a
  timezone; the browser converts the viewer's local day/month boundaries to instants
  (`frontend/src/calendar/dateRange.ts`) and buckets results into local days.
- `to` must be after `from` and the range at most 62 days (enough for a six-week month grid).
  Lessons without a start time never appear.

### Frontend
- `LessonCalendar` component: month grid (a real `<table>` with column headers, caption, `<time>`
  elements, `aria-current="date"` on today), previous/next/today buttons, loading, empty, error and
  success states, horizontal scroll on narrow screens, logical CSS properties (RTL), light/dark via
  the existing theme tokens. Weekday and month names come from the browser locale.
- Admin: new **Calendar** page (`/admin/calendar`) with a course filter.
- Teacher: new **Calendar** page (`/teacher/calendar`) and a nav; the dashboard now shows **today's
  lessons** and **assigned courses** from the API. Pending grading remains an empty state until
  Phase 5.

## Verification
- `./mvnw test`: 128/128 pass (8 new in `LessonCalendarControllerTest`: teacher sees only assigned
  courses, half-open boundaries and unscheduled lessons, a Berlin-vs-UTC day boundary, course
  filter, invalid ranges, anonymous/wrong-role rejection, localized teacher courses).
- `npm run lint` (only the 2 pre-existing warnings remain) and `npm run build` pass.
- **Manual browser check** against the real dev backend with throwaway data (removed afterwards):
  admin calendar shows all five seeded lessons on the right local days with Completed / Cancelled /
  Draft labels (09:00 UTC rendered as 10:00 local); next month shows the empty state; teacher
  dashboard shows today's two lessons and only the assigned course; teacher calendar shows the
  same lessons; no console errors.

## Known limitations
- Month view only (no week/day view); weeks start on Monday regardless of locale.
- "Today" is fixed when the page loads (a tab left open across midnight is stale until reload).
- Not browser-tested: Arabic RTL rendering and a narrow phone viewport (CSS is written with
  logical properties and a scroll container, but it was not visually checked). No frontend test
  framework exists yet.
- Calendar entries are read-only; creating/editing lessons from the UI is not built yet.

## Recommended next task
#50 cancellation and makeup workflows with audit rows.
