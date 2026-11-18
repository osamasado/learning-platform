# Task 37: Dev-only seed data (issue #85)

## Why
No account or learning content existed locally, so nothing built in Phases 3 to 5 could be used end to end (the
student and teacher screens from #77 to #80 had never been opened with real data).

## What was done
- `DevDataSeeder` (package `dev`): creates an admin, a teacher and two students (all `active`), one published course
  "German A1 (dev sample)" with the teacher assigned and both students actively enrolled, and three lessons: lesson 1
  (`always`) with a text block, a link and the **Greetings quiz**; lessons 2 and 3 are `sequential`.
- The quiz is `required_to_unlock`, 3 attempts, pass mark 50, 10 points, with one question of each auto-graded type
  (single choice, multiple choice, true/false, short text) and a **file upload** question that a teacher grades. So the
  full flow can be tried: student answers and uploads, submits, waits, teacher grades, lesson 2 unlocks.
- `DevDataSeedRunner` runs it at startup only when `app.dev-seed.enabled=true`; only `application-dev.properties` sets that.
  The seeder also throws if the `prod` profile is active or `app.dev-seed.password` is empty.
- Idempotent: nothing happens once `admin@learning.test` exists. To re-seed, drop the local database volume.
- No attempts or uploaded files are seeded: the student creates those in the UI.
- README documents the accounts.

## Dev credentials
All four accounts share the password `app.dev-seed.password` from `application-dev.properties`. It is a committed,
throwaway value for the local Docker database. It is never read in other profiles. Do not reuse it anywhere.

## Verification
- `DevDataSeederTest` 4/4 pass: accounts for every role and idempotent re-run; the seeded student can log in, sees the
  course, lesson 2 is locked and the quiz is listed as required; the seeded teacher sees the course with 2 students and
  the admin can log in; the seeder refuses the `prod` profile and a missing password.
- The test calls the seeder inside a rolled-back transaction, so it does not leave sample data in the shared test database.
- The full backend suite was not re-run.
- **Run for real** (`spring-boot:run` with the `dev` profile against the Docker Postgres): the seed was created at startup,
  the API login as the seeded student worked, and in Chrome the login redirected to `/student`, the dashboard showed the
  course with 0% and the next lesson, the lesson page showed its text, link and the quiz, the quiz page opened, and
  "Start attempt 1" displayed the questions. This is the first time the Phase 5 student UI ran against a real backend.
- **Not yet exercised in the browser:** answering and saving, the file upload (multipart + CSRF), submitting, the
  teacher grading screens, and the lesson unlock after passing.

## Known limitations
- Seeded content is English only, and the sample link points to a public Wikipedia page.
- Only runs against a fresh database; it does not repair partially modified data.

## Recommended next task
Use the seeded accounts to check the student and teacher flows in a browser and fix what that finds.
