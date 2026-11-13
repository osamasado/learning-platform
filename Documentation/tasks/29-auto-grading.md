# Task 29: Auto-grading for objective questions (Phase 5, issue #64)

## What was done

### Schema (migration `V17__add_attempt_and_answer_grading.sql`)
- `answers`: `is_correct` (nullable) and `score` (>= 0). Both are NULL until the answer is graded.
- `assignment_attempts`: `score` (total of the graded answers so far) and `graded_at`. A check keeps
  `status = 'graded'` and `graded_at` in step. The teacher grading issue (#66) writes to the same columns.

### Scoring rules (`AnswerScorer`, pure code, no database)
- **Single choice and true/false:** full points when the one correct option is selected, otherwise 0.
- **Multiple choice, partial credit:** `points * max(0, right - wrong) / totalCorrect`, rounded half-up to two
  decimals. Each correct option selected adds a share, each wrong one removes a share, and the result never
  goes below 0. The answer is marked correct only when the selection is exactly the set of correct options.
  Example (4 points, 3 correct options): one right gives 1.33, two right 2.67, two right plus one wrong 1.33.
- **Short text:** full points when the answer equals an accepted answer after trimming, collapsing white
  space, Unicode normalization (composed and decomposed umlauts are equal), and ignoring case. Accents and
  umlauts still matter ("Muller" is not "Mueller" or "Muller" with an umlaut), and punctuation counts. There is
  no partial credit.
- **Questions that need a teacher** (`auto_graded = false`, for example short text without accepted answers)
  are never auto-scored.

### When grading happens
`POST /student/attempts/{id}/submit` grades in the same transaction:
- Every auto-graded question is scored; an unanswered one counts as 0 (no answer row is created).
- If the student **answered** a question that needs a teacher, the attempt stays `submitted`, its `score`
  holds the auto-graded subtotal, and that answer stays ungraded. Unanswered teacher questions leave nothing
  to grade.
- Otherwise the attempt becomes `graded` with `graded_at` set and a final score.

### What students see
- Results are shown **only when the whole attempt is `graded`**: `score`, `maxScore`, and per answer
  `correct` and `score`. While the attempt is open, or submitted and waiting for a teacher, they are all
  null.
- Answer keys are never exposed in any response: no correct options, no accepted answers. Students learn
  per answer whether it was right and how many points it earned, nothing more.
- The student assignment view has a new `score` field: the student's result by the assignment's scoring
  policy over fully graded attempts (`highest` takes the best one, `latest` the most recent one), or null
  when none is graded yet.

## Verification
- `./mvnw test`: 213/213 pass (11 new):
  - `AnswerScorerTest` (6, no Spring): single choice and true/false, partial credit for multiple choice,
    the floor at zero, rounding, short-text normalization (case, white space, umlauts, composed vs
    decomposed), and short text without a key.
  - `StudentAssignmentControllerTest` (5 new, plus one existing assertion updated because a fully
    auto-graded attempt is now `graded` rather than `submitted`): grading of all question types with stored
    results, unanswered questions and a perfect attempt, results hidden while open (and nothing stored before
    submit), a question waiting for a teacher, and the highest/latest policy.

## Known limitations
- A manually graded question keeps the attempt `submitted` until #66 adds teacher grading; nothing can
  finish such an attempt yet.
- A wrong short-text answer scores 0 even when a teacher would accept it; #66 will let teachers adjust
  scores (the stored result can be overwritten there).
- No negative marking, no per-question grading options (case-sensitive or fuzzy matching), no regrade when
  an answer key changes (the authoring freeze from #63 makes that impossible once attempts exist).
- Results are shown as soon as an attempt is graded. A "release results later" policy is not part of this
  slice.
- Frontend not touched (no student app shell yet).

## Recommended next task
#65 file and audio submissions, or #66 teacher grading (which finishes the attempts waiting for a teacher).
