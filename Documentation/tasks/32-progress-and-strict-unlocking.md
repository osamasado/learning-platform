# Task 32: Progress dashboards and strict lesson unlocking (Phase 5, issue #67)

## What was done

### Strict unlocking (replaces the interim sequential rule)
A `sequential` lesson opens only when the student has **completed the previous visible, non-cancelled lesson**
and has **passed every published, required-to-unlock assignment of that lesson**. Lock reasons:
`previous_lesson_incomplete` (checked first) and the new `required_assignment_not_passed`. The rule lives in
`StudentLessonService.sequentialLockReason` and is evaluated on every request, so it covers lesson listing,
opening and completing a lesson, the lesson's assignments and attempts, and private media of the lesson, all
through direct API calls. `always` and `scheduled` lessons are unchanged. Draft assignments and assignments
that are not required never block; a gate on a cancelled lesson is skipped with that lesson.

### What "passed" means (`AssignmentResultService`, one shared definition)
- The result is the best fully graded attempt (`highest`) or the latest fully graded attempt (`latest`).
  An attempt still waiting for a teacher does not count.
- Passed when the result is at least `passPercentage` percent of the maximum score (sum of question points).
- New column `assignments.pass_percentage` (migration `V20`, default 50, 0 to 100). It is part of the
  authoring API (`passPercentage` on create and update, and in `AssignmentDto`). Students see
  `passPercentage` and `passed` on their assignment view.
- With `latest`, a later failed attempt takes a pass (and the unlock) away again. This is evaluated live.

### Student API
- `GET /api/v1/student/courses`: the student's **active** enrollments with `totalLessons`, `completedLessons`,
  `percentComplete` and the `nextLesson` (first open lesson not yet completed).
- `GET /api/v1/student/courses/{courseId}/progress`: the same totals plus every visible lesson with its lock
  state and progress, and the published assignments of **unlocked** lessons with `status`
  (`not_started`, `in_progress`, `submitted` = waiting for a teacher, `graded`), attempts used, score, max
  score, pass mark and `passed`. Assignments of locked lessons are not revealed. Cancelled lessons are listed
  but do not count towards the totals; drafts are invisible. A course without an active enrollment gives 403,
  an unknown course 404.

### Teacher API
- `GET /api/v1/teacher/dashboard`: for each assigned course the active students, lessons, average completion
  and pending grading count, plus the total and the 10 oldest attempts waiting for grading (student, assignment,
  submission time).
- `GET /api/v1/teacher/courses/{courseId}/progress`: per active student the completed lessons, percentage,
  passed required assignments and last activity. An unassigned teacher gets 403.

### Other
- `CourseTitles.resolve` (locale, then English, then any translation, then the slug) is now shared by the
  teacher course list and the dashboards; it also tolerates a course without a loaded translation list.

## Verification
- `./mvnw test`: 236/236 pass (10 new in `ProgressAndUnlockingControllerTest`):
  - required assignment blocks lesson 2 through direct calls (lesson, assignments, complete, listing), the
    previous-lesson reason comes first, a failed attempt keeps it locked and exactly 50 percent passes;
  - pass mark as a share of the maximum (100 percent), `highest` versus `latest` scoring, including losing the
    unlock again;
  - an attempt waiting for a teacher does not count until the teacher grades it as passed;
  - draft and optional assignments do not block, only the previous lesson's gate counts;
  - a gate on a cancelled lesson is skipped;
  - authoring defaults and validation of `passPercentage` (101 and -1 rejected);
  - student dashboard (only active enrollments, cancelled and draft lessons excluded, next lesson);
  - course progress (assignment states and hiding assignments of locked lessons);
  - ownership and enrollment checks (other student, teacher, anonymous, unknown course);
  - teacher dashboard and course progress for assigned courses only, and refusal of students and outsiders.

## Known limitations
- **No frontend.** The student dashboard, course progress view and the teacher dashboard screens from the issue
  are not built (the API is ready); there is still no student app shell. This is the main open work of Phase 5.
- A student who used all attempts without reaching the pass mark stays locked out of the next lesson; there is
  no teacher override or reset-attempts action yet.
- The pass mark is per assignment; there is no course-level completion rule, certificate or progress history.
- "Today's lessons" for teachers is covered by the existing calendar endpoint, not repeated on the dashboard.
- The dashboards compute from live data per request (several queries per course and student); fine for class
  sizes in this product, and worth caching or a reporting query if courses grow large.

## Recommended next task
Phase 5 backend is complete. Next: the Phase 5 frontend (student app shell, assignment taking, dashboards and
the teacher grading screens), or start Phase 6 (payments).
