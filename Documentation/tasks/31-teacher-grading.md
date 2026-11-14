# Task 31: Teacher grading (Phase 5, issue #66)

## What was done

### Schema (migration `V19__add_teacher_feedback_and_grader.sql`)
- `answers.feedback`: teacher feedback on one answer.
- `assignment_attempts.feedback` and `grader_id` (user, `ON DELETE RESTRICT`): feedback on the whole attempt and
  the teacher who last graded it.
- Index on `(assignment_id, status)` for the submissions list.

### Teacher API (`TeacherGradingController`, all under `/api/v1/teacher`)
Every route first checks the teacher is assigned to the assignment's course (unknown id gives 404, unassigned
teacher gives 403). Students, admins and anonymous callers are refused by the URL rules.
- `GET /assignments/{assignmentId}/submissions[?status=submitted|graded]`: submitted and graded attempts, oldest
  submission first, with the student, score, max score and `pendingAnswers` (answers still without a score).
  `status=submitted` is the pending-grading list. Open attempts are never listed.
- `GET /attempts/{attemptId}`: the grading view. Every question of the assignment with the student's answer
  (selected option texts, text, or uploaded file id and name), whether it was answered, correctness, score and
  feedback. Files open through `POST /api/v1/media/{id}/signed-url` (assigned teachers are allowed, see #65).
  An attempt the student has not submitted yet gives 400.
- `PUT /attempts/{attemptId}/grade`: body `{ "answers": [{questionId, score?, feedback?}], "feedback"? }`.

### Grading rules (`GradingService`)
- Only submitted or graded attempts can be graded.
- A teacher can score any **answered** question: first score for manual questions, or an override of an
  auto-graded one (for example a short-text answer the key missed). Unanswered questions have nothing to grade
  (400).
- A score is 0 to the question's points, two decimals. An answer is marked correct when it got full points.
- `null` score or feedback leaves the stored value as it is; blank feedback clears it. At least one change must
  be sent, and each answer entry needs a score or feedback.
- All entries are validated before anything is written, so a bad entry changes nothing.
- The attempt score is always the sum of its answer scores. The attempt becomes `graded` (with `graded_at` and
  `grader_id`) once every answered question has a score; until then it stays `submitted` with the subtotal.
  Graded attempts can be adjusted again.
- **Audit:** every grade call writes an `audit_events` row in the same transaction: action `attempt_graded`, or
  `attempt_regraded` when the attempt was already graded; entity type `assignment_attempt`; actor is the
  teacher; detail has the old and new score, max score, status change, number of answers changed and whether
  feedback was updated (CLAUDE.md section 7: audit grades).

### Student view
When the attempt is `graded` the student sees the attempt feedback and the per-answer feedback next to the score
and correctness from #64. Before that they stay hidden. Existing rules still hold: no answer keys are exposed.

## Verification
- `./mvnw test`: 226/226 pass (6 new in `TeacherGradingControllerTest`):
  - grading manual answers, then the student sees score and feedback (hidden before);
  - partial grading keeps the attempt `submitted`, completing it grades it, later adjustments and an override of
    an auto-graded answer, and the audit rows (actions, actor, detail);
  - invalid grades (above the points, negative, unanswered or unknown question, no change, duplicates, empty
    body, one bad entry next to a good one) change nothing and write no audit row;
  - open attempts cannot be graded or opened, and stay out of the list;
  - the submissions list, pending counts, status filter and invalid filter;
  - access: unassigned teacher, student, admin and anonymous callers are refused, unknown ids give 404.

## Known limitations
- **No frontend.** The teacher UI (pending grading list and grading screen) from the issue is not built; the
  API is ready for it. Together with the missing student app shell this is the main open front-end work.
- Admins cannot grade (the spec's grading routes are teacher routes). Add admin routes if needed.
- Teacher feedback is plain text; no per-criterion rubric, no regrade requests from students.
- Students are not notified when an attempt is graded (notifications come with Phase 8 templates).
- Grading a graded attempt overwrites earlier scores; the audit detail records old and new totals, not each
  answer's previous score.
- Two teachers grading the same attempt at once is not tested. The attempt row has a version column, so a
  stale save should be rejected, but how that surfaces to the client (error status and message) is unverified.

## Recommended next task
#67 progress dashboards and strict lesson unlocking (previous lesson completed and required assignments
passed), which uses the graded scores from #64 and this slice.
