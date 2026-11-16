# Task 34: Student lesson page (Phase 5 frontend, issue #78)

## What was done
- **Route** `/student/lessons/:lessonId` (student role only), reached from the course page and from the
  "Next lesson" link on the dashboard. Locked lessons are no longer links on the course page.
- **Lesson page** from `GET /student/lessons/{id}`: title, description, schedule, a "Join live lesson" button when the
  lesson has a meeting link, the content blocks, and the lesson's assignments (due date, attempts used, pass mark,
  score, passed) from `GET /student/lessons/{id}/assignments`.
- **Content blocks**: `text` is rendered as plain text (never as HTML); uploaded video/audio play in a media element and
  documents download, all through a short-lived signed URL requested via `POST /media/{id}/signed-url`; `link` blocks
  open in a new tab with `rel="noopener noreferrer"`.
- **Untrusted links**: teacher-authored URLs (meeting link, link content) are only rendered when they are `http(s)`
  (`safeUrl.ts`), so a stored `javascript:` or `data:` URL cannot run in a student's browser.
- **Mark as completed** button (`POST /student/lessons/{id}/complete`) with saving and error states; completed lessons
  show a "Completed" status instead.
- **Locked lessons**: a 403 from the API carries the lock `reason`; the page shows "Lesson unavailable" with the same
  wording as the course page. To support this, `ApiError` now keeps the problem's `reason` and `useFetch` returns it as
  `errorReason`. The API base URL is exported so media URLs can be built.

## Verification
- `npm run build` (tsc + vite): passes.
- `npm run lint`: 0 errors, the same 2 warnings as before (`useFetch.ts` line moved, `AuthContext.tsx`).
- **Not verified in a browser** and no frontend tests (no test runner, no seed data to log in with).

## Known limitations
- Assignments are listed but not yet openable; attempts, answering and results are #79.
- Signed media URLs expire after a short time; a page left open for long needs a reload to play media again.
- Completing a lesson reloads the page data, so the content briefly shows the loading state.
- English only (no i18n layer yet); see task 33.

## Recommended next task
Assignment taking and results (#79), or the dev-only seed so the student pages can be checked in a browser.
