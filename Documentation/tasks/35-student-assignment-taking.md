# Task 35: Student assignment taking and results (Phase 5 frontend, issue #79)

## What was done
### Backend (one small addition)
- `GET /api/v1/student/assignments/{assignmentId}/attempts`: the student's own attempts, oldest first, in the same
  `AttemptDto` as the other attempt endpoints (scores, correctness and feedback only once an attempt is graded). The UI
  needs it because past results could not be read before: there was no way to list attempts. Same checks as the
  assignment itself (published, active enrollment, lesson unlocked; another student gets 403, anonymous 401).

### Frontend
- Route `/student/assignments/:assignmentId`, linked from the lesson page and the course page.
- **Overview**: instructions, due date, attempts used, points, pass mark, the student's result and a "Passed" status.
- **Start / continue**: "Start attempt N" (with attempts left), "Continue attempt N" for an open attempt, and messages
  when the due date has passed, all attempts are used, or the assignment has no questions.
- **Answering** all six question types: single choice and true/false (radio group), multiple choice (checkboxes), short
  text, and file / audio upload (file picker limited to PDF/PNG/JPG or MP3/WAV/OGG; the upload is sent straight away,
  can be replaced or removed, and the uploaded file can be opened). Each question is a fieldset with a legend or a
  labelled input.
- **Save answers** (explicit) and **Submit attempt** with an in-page confirmation step (no browser dialog). Submitting
  saves first, then submits.
- **Results**: every submitted or graded attempt, newest first. Waiting for grading says so; a graded attempt shows the
  score, teacher feedback, and per question the student's answer, correct/incorrect, points and feedback.
- API client: multipart upload (`postForm`; the browser sets the boundary), plus the new calls in `api/student.ts`.
- Server errors (due date passed, attempt limit, locked) are shown from the API message.

## Verification
- Backend: `StudentAssignmentControllerTest` 14/14 pass, including the new test for the attempts list (own attempts
  oldest first with the right states, another student 403, anonymous 401). **The full backend suite was not re-run** for
  this change (the change is additive; the other 235 tests were not executed again).
- Frontend: `npm run build` passes; `npm run lint` has 0 errors and the 2 pre-existing warnings.
- **Not verified in a browser** and no frontend tests (no test runner, no seed data to log in with). The upload flow in
  particular, which needs a real multipart request and CSRF, has only been type-checked.

## Known limitations
- Unsaved answers are lost if the student leaves the page without saving (no autosave, no warning).
- A student can only open a file download, not preview it.
- The due-date check on the page uses the time the page was opened; the server is the authority.
- No attempt timer or per-question navigation (all questions on one page).
- English only (no i18n layer yet).

## Recommended next task
Teacher dashboard, submissions and grading screens (#80), preferably after a dev-only seed so Phase 5 can be seen
running.
