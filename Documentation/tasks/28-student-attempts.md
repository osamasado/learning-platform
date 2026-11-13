# Task 28: Student assignment attempts and answers (Phase 5, issue #63)

## What was done

### Schema (migration `V16__create_assignment_attempts.sql`)
- `assignment_attempts`: assignment, enrollment, `attempt_number`, `status` (`in_progress`, `submitted`;
  `graded` is allowed for the grading issues), `started_at`, `submitted_at`, `duration_seconds`, optimistic
  `version`. Unique per (assignment, enrollment, attempt number), and a partial unique index allows only
  **one open attempt** per student and assignment even when two requests race.
- `answers`: attempt, question, `text_response`; unique per (attempt, question). Selected options live in
  `answer_selected_options` (answer, option) with real foreign keys.
- Attempts are historical, so assignment and enrollment references use `RESTRICT`; answers cascade from
  their attempt. Scores, correctness, and feedback columns come with grading (#64, #66).

### Student API (`StudentAssignmentController`, role-protected by `/api/v1/student/**`)
| Route | Purpose |
|---|---|
| `GET /student/lessons/{lessonId}/assignments` | published assignments of an unlocked lesson |
| `GET /student/assignments/{id}` | one assignment with its questions |
| `POST /student/assignments/{id}/attempts` | start an attempt (201), or return the open one (200) |
| `GET /student/attempts/{id}` | the attempt with saved answers |
| `PUT /student/attempts/{id}/answers` | save answers |
| `POST /student/attempts/{id}/submit` | submit |

- **No answer keys ever reach students**: the student DTOs have no `correct` flag and no accepted answers
  (a test checks the JSON).
- **Access:** drafts are invisible (404). Every route needs an active enrollment, and assignment routes
  also need the lesson to be unlocked, using the same lesson rules as before (locked and cancelled lessons
  give 403 with the lock reason). Another student's attempt, an attempt from before a re-enrollment, and
  attempts of a course the student is not in all give 403; an unknown id gives 404.
- **Attempt policy:** a past due date blocks starting; `maxAttempts` limits attempts counted across all
  statuses; starting while one is open resumes it.
- **Saving answers:** each entry replaces the stored answer for its question and an empty one clears it.
  Choice questions take option ids (single choice and true/false at most one, options must belong to that
  question, no duplicates, no text); short-text questions take text only. All entries are validated before
  anything is written, so one bad entry saves nothing.
- **Submitting:** unanswered questions are allowed; the attempt records `submittedAt` and
  `durationSeconds` and is final (saving or submitting again gives 400).
- Saving and submitting also need the lesson to be still unlocked, the assignment still published, and the
  due date not passed.

### Authoring is frozen once students start (closes the TODO from #61)
Once any attempt exists, adding, changing, or removing questions or options, unpublishing, and deleting
the assignment all give 400. Title, instructions, due date, attempt limit, and the unlock flag stay
editable.

## Verification
- `./mvnw test`: 202/202 pass (8 new in `StudentAssignmentControllerTest`): visibility and no answer keys,
  full start/answer/replace/clear/submit flow and resume, attempt limit, due date at start/save/submit,
  every invalid answer shape (and that nothing is saved), ownership (classmate, stranger, teacher,
  anonymous, missing CSRF), locked/cancelled/unpaid access including a lesson cancelled mid-attempt, and
  the authoring freeze.
- One test failure of my own showed up and was fixed in the code: a bad entry in a save request did not
  undo earlier valid entries inside the test's shared transaction. The service now validates everything
  before writing, so it does not depend on the rollback.

## Known limitations
- **No student UI yet.** The frontend has no student area at all (no student layout, dashboard, course
  list, or lesson pages), so the "student UI for taking an assignment" part of #63 is not done. It needs a
  student app shell first; see the recommendation below.
- A due date that passes while an attempt is open blocks saving and submitting, and the attempt stays
  `in_progress`. There is no late-submission policy or auto-submit.
- No scores, correctness, or feedback yet: auto-grading is #64, teacher grading #66. File and audio answers
  are #65.
- No time limit per attempt, and `duration_seconds` is simply submit time minus start time.
- Required assignments do not affect lesson unlocking yet (#67).

## Recommended next task
Either #64 auto-grading, or first a new issue for a student app shell (layout, course and lesson lists,
assignment taking) so the student-facing features from #62 and #63 become usable in the browser.
