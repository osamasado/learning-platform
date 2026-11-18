# Task 36: Teacher dashboard, submissions and grading screens (Phase 5 frontend, issue #80)

## What was done
No backend change: this slice uses the Phase 5 teacher API (#66, #67) as it is.

- **Teacher dashboard** (`/teacher`, replaces the "coming in Phase 5" placeholder): today's lessons (unchanged), assigned
  courses from `GET /teacher/dashboard` (active students, lessons, average completion, waiting for grading, each linking
  to the course), and **Pending grading** with the oldest waiting attempts and a "Grade" link. When more attempts wait than
  are shown, a note says so.
- **Course page** (`/teacher/courses/:courseId`): per-student progress (lessons completed, required assignments passed,
  last activity) and the course's lessons with their assignments; published assignments link to their submissions.
- **Submissions** (`/teacher/assignments/:assignmentId/submissions`): filter "Waiting for grading" (default), "Graded" or
  all; student, attempt, status (with answers still to score), score, submission time, and a Grade / Review link.
- **Grading screen** (`/teacher/attempts/:attemptId`): every question with the student's answer, automatic result where
  there is one, a score field (0 to the question's points) and feedback per answer, overall feedback, and Save grade.
  Uploaded files open through the signed-URL endpoint. The page tells the teacher whether the student can now see the
  result (all answers scored) or whether answers still need a score.
- Only changed scores and feedback are sent, so saving never turns untouched automatic scores into teacher overrides.
  Unanswered questions cannot be scored and show no fields. Client-side range checks mirror the server's; the server's
  error message is shown for anything else (for example a teacher not assigned to the course).
- Accessibility: labelled inputs, a fieldset and legend per question, table headers with `scope`, and hidden text so each
  "Grade" / "Submissions" link names its student or assignment.

## Verification
- `npm run build` (tsc + vite): passes. `npm run lint`: 0 errors and the same 2 pre-existing warnings.
- **Not verified in a browser** and no frontend tests (no test runner, no seed data to log in with). Backend tests were
  not re-run: nothing in the backend changed.

## Known limitations
- The pending list on the dashboard is capped by the API (10 oldest); the rest are reached per assignment via the course page.
- The course page loads assignments with one request per lesson (fine for course sizes in this product).
- No teacher override when a student exhausted attempts, no bulk grading, no student notification when graded.
- English only (no i18n layer yet).

## Recommended next task
The whole Phase 5 UI now exists but has never been seen running: add a dev-only seed (admin, teacher, student, a course
with lessons and an assignment) and check the student and teacher flows in a browser. Then either the i18n layer
(Arabic, English, German, RTL) or Phase 6 (payments with Stripe).
