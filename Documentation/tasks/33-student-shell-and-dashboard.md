# Task 33: Student app shell and course dashboard (Phase 5 frontend, issue #77)

## What was done
First slice of the Phase 5 UI. The backend (#63-#67) already existed; this adds the student area that uses it.

- **Student area** under `/student`, guarded by `ProtectedRoute` for the `student` role (anonymous users go to
  `/login`, other roles to `/`). `StudentLayout` mirrors the teacher layout: navigation, theme toggle, user email, log out.
- **Login redirect**: students now land on `/student` after login (before, they landed on `/`).
- **My courses** (`/student`): one card per active enrollment from `GET /student/courses` with a progress bar,
  completed/total lessons and the next lesson. Messages for loading, error, no enrollments, "all lessons completed" and
  "no lesson open right now".
- **Course page** (`/student/courses/:courseId`) from `GET /student/courses/{id}/progress`: progress bar, every lesson
  with its state (progress, or the lock reason in words) and a table of the assignments of unlocked lessons with status,
  score, pass mark and attempts used. Empty and error states (a 403/404 shows the API message).
- **API client**: `api.put` and `api.delete` added (needed by the next slices; unused here). New `api/student.ts`
  and student types in `api/types.ts`.
- Accessibility: semantic headings, labelled `progressbar`, table headers with `scope`, `role=status`/`alert` states,
  logical CSS properties (works with the existing RTL switch).

## Verification
- `npm run build` (tsc + vite): passes.
- `npm run lint` (oxlint): 0 errors, 2 warnings that already existed (`useFetch.ts`, `AuthContext.tsx`).
- **Not verified in a browser** and no frontend unit tests were written: the project has no frontend test runner yet.
  The pages were type-checked against the backend DTO shapes only.

## Known limitations
- Lessons are listed but not clickable yet; the lesson page is #78 and assignment taking is #79.
- **No translations.** The frontend has no i18n layer at all (every existing screen is English only), so the new screens
  are English only too. CLAUDE.md's definition of done asks for Arabic, English and German; adding an i18n layer is a
  cross-cutting change that should be its own task rather than being slipped into this slice.
- No frontend tests (see above).

## Recommended next task
Student lesson page (#78).
