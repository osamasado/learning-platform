# Task 26: Assignment schema and authoring (Phase 5, issue #61)

## What was done

### Schema (migration `V14__create_assignments.sql`)
- `assignments`: lesson, title, instructions, due date, `max_attempts` (1-100), `attempt_scoring`
  (`highest` or `latest`), `required_to_unlock`, `status` (`draft` / `published`), optimistic-lock
  `version`, timestamps.
- `questions`: assignment, type (`single_choice`, `multiple_choice`, `true_false`, `short_text`), prompt,
  `points` (`NUMERIC(6,2)`, > 0), sort order, `accepted_answers TEXT[]` (the answer key of short-text
  questions), `auto_graded` flag.
- `question_options`: question, text, sort order, `is_correct`.
- Deleting a lesson cascades to its assignments, questions, and options (dependents without independent
  value). The later attempts/answers tables will reference assignments and questions with `RESTRICT`, so
  authored content that has student work can never be removed by a cascade.
- **Deviation from the data model list:** the maximum score is not a stored column. It is the sum of the
  question points and is returned as `maxScore`, so it cannot drift from the questions.

### API (`assignment` package)
Teacher routes verify assignment to the course (404 for unknown ids, 403 for unassigned teachers). Admin
routes do the same operations without that check. Students get 403 and anonymous users 401.

| Teacher | Admin |
|---|---|
| `GET/POST /teacher/lessons/{lessonId}/assignments` | `GET/POST /admin/assignments?lessonId=` |
| `GET/PATCH/DELETE /teacher/assignments/{id}` | `GET/PATCH/DELETE /admin/assignments/{id}` |
| `POST /teacher/assignments/{id}/questions` | `POST /admin/assignments/{id}/questions` |
| `PATCH/DELETE /teacher/assignments/{id}/questions/{questionId}` | same under `/admin/assignments/...` |

Responses are the authoring view and include answer keys; they must never be reused for students (the
student view comes with the attempts and auto-grading issues).

### Rules
- New assignments are drafts. Defaults: 1 attempt, highest score counts, not required to unlock.
- Publishing needs at least one question; a published assignment cannot be deleted or lose its last
  question (unpublish first). Only drafts can be deleted.
- A cancelled or completed lesson cannot get new assignments, and its assignments cannot be edited.
- Question shapes are validated together with the options:
  - single choice: 2-10 options, exactly one correct;
  - multiple choice: 2-10 options, at least one correct;
  - true/false: exactly two options, exactly one correct (the client supplies the two options);
  - short text: no options; accepted answers are optional (trimmed). Without them the question is marked
    `autoGraded = false` and needs manual grading.
- Accepted answers on a choice question, or options on a short-text question, are rejected.
- Question PATCH: a non-null `options` list replaces all options, a non-null `acceptedAnswers` list
  replaces the answer key, the type cannot change, and the combined result is re-validated (a rejected
  update changes nothing).
- Questions get the next sort order when none is given.

## Verification
- `./mvnw test`: 186/186 pass (12 new in `AssignmentControllerTest`): full authoring of all four question
  types with `maxScore` and defaults; every invalid shape; manual-grading flag; option replacement and
  re-validation; publish and delete rules; cancelled lesson; cascade on deleting a draft lesson; ownership
  (unassigned teacher gets 403 on every route, unknown ids 404); anonymous and student rejection; admin
  flow.
- Two of my own mistakes showed up and were fixed: two controllers were named
  `TeacherAssignmentController` (the existing admin one assigns teachers to courses), so mine are
  `TeacherAssignmentAuthoringController` and `AdminAssignmentAuthoringController`; and one test needed a
  clean persistence context to see the database cascade.

## Known limitations
- **TODO (attempts issue #63):** once students can start attempts, structural edits (questions, options,
  points) to an assignment that already has attempts must be rejected. Nothing can have attempts yet.
- Students cannot see assignments yet; the student view, attempts, and grading are later issues.
- File and audio questions are added in #65.
- PATCH cannot clear a due date once set (null means "not changed"), the same convention as lessons.
- No frontend for authoring yet; it is built together with teacher grading (#66).
- Option and answer text is plain text, with no localization or rich formatting.

## Recommended next task
#62 lesson progress and completion.
