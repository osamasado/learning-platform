# Task 30: File and audio submissions (Phase 5, issue #65)

## What was done

### Schema (migration `V18__add_upload_questions_and_answer_files.sql`)
- `questions.question_type` also allows `file_upload` and `audio_upload`.
- `answers.media_asset_id` points at a private media asset (V12). `ON DELETE RESTRICT`: a file that an answer
  still uses cannot be removed from under it.

### Authoring
- `file_upload` and `audio_upload` are normal question types in the assignment authoring API. They take no
  options and no accepted answers (both are rejected with 400) and are always `autoGraded = false`: a teacher
  grades them (issue #66).

### Student upload
- `POST /api/v1/student/attempts/{attemptId}/questions/{questionId}/file` (multipart, part name `file`)
  stores the file as the answer to that question and returns the attempt. Uploading again replaces the file.
- `DELETE` on the same path removes the file answer.
- The same rules as every student answer apply: the attempt must be open and owned by the student's current
  active enrollment, the lesson must be unlocked, the assignment published and not past its due date.
- Accepted types: `file_upload` takes `pdf`, `png`, `jpg`, `jpeg`; `audio_upload` takes `mp3`, `wav`, `ogg`.
  `MediaService.upload` applies the existing media rules on top: extension allow-list, declared content type
  that matches the extension, magic-byte check, size limit (`app.media.max-file-size-bytes`), empty-file check,
  filename sanitising, and the per-user upload rate limit (`app.media.upload-rate-limit-per-minute`, 429 when
  exceeded).
- An upload question cannot be answered through `PUT .../answers` (400), and a choice or text question
  cannot be answered with a file (400).
- `AttemptDto.AnswerDto` has `mediaAssetId` and `fileName`; the bytes are fetched through a signed URL.

### Submitting
- A submitted file counts as an answered manual question, so the attempt stays `submitted` with its
  auto-graded subtotal until a teacher grades it (#66). An upload question left empty leaves nothing to grade.
  The attempt is locked after submit: no more uploads or removals.

### Who can open a submitted file (`MediaAccessService`)
Through `POST /api/v1/media/{assetId}/signed-url`, then the short-lived signed content URL (unchanged):
- the **owning student** (the file is an answer of one of their own attempts),
- a **teacher assigned to the course** of the assignment,
- **admins**.
Other students, including classmates in the same course, and unassigned teachers get 403; anonymous users 401.

## Verification
- `./mvnw test`: 220/220 pass (7 new in `SubmissionUploadControllerTest`): authoring of both types and the
  rejected options/accepted answers; upload, replace and remove; type and media rules (wrong extension for the
  question, `.exe`, HTML renamed to `.pdf`, empty file, wrong question type, JSON answer for an upload
  question, question of another assignment); submit leaves the attempt waiting for a teacher and locks
  uploads; access matrix (owner, assigned teacher, admin allowed; other student, unassigned teacher,
  anonymous denied; the downloaded bytes equal the upload); rate limit; teacher role, withdrawn student and
  anonymous callers are refused.

## Known limitations
- A replaced or removed file stays in storage with its metadata row, unreferenced and unreachable. A cleanup
  job belongs with the privacy and retention work (Phase 8).
- Uploads are validated by extension, content type and file header only; there is no virus scan or audio
  decoding (a real-looking header with a broken body passes).
- Audio is uploaded, not recorded in the browser; an in-browser recorder needs the student UI.
- The teacher cannot yet see or grade submissions (#66). The student UI is not started (no student app shell).
- The rate limiter is in memory, as for teacher uploads.

## Recommended next task
#66 teacher grading: submissions list, manual scores and feedback (this is what finishes attempts waiting for
a teacher), audit rows for grades.
