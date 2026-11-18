import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { API_BASE_URL, ApiError } from "../api/client";
import { teacherApi } from "../api/teacher";
import type { GradeRequest, TeacherAttempt, TeacherQuestionAnswer } from "../api/types";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";

interface Draft {
  score: string;
  feedback: string;
}

function initialDrafts(attempt: TeacherAttempt): Record<string, Draft> {
  const drafts: Record<string, Draft> = {};
  for (const q of attempt.questions) {
    drafts[q.questionId] = { score: q.score === null ? "" : String(q.score), feedback: q.feedback ?? "" };
  }
  return drafts;
}

function describeAnswer(q: TeacherQuestionAnswer): string {
  if (!q.answered) return "Not answered";
  if (q.selectedOptions.length > 0) return q.selectedOptions.join(", ");
  return q.textResponse ?? "";
}

function GradingForm({ initial }: { initial: TeacherAttempt }) {
  const [attempt, setAttempt] = useState(initial);
  const [drafts, setDrafts] = useState(() => initialDrafts(initial));
  const [feedback, setFeedback] = useState(initial.feedback ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  async function openFile(mediaAssetId: string) {
    setError(null);
    try {
      const signed = await teacherApi.signedMediaUrl(mediaAssetId);
      // Served as an attachment: this downloads the file and keeps the page open.
      window.location.assign(`${API_BASE_URL}${signed.url}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  function validate(): string | null {
    for (const q of attempt.questions) {
      const raw = drafts[q.questionId].score.trim();
      if (raw === "") continue;
      const value = Number(raw);
      if (!q.answered) return `Question "${q.prompt}" was not answered, so it cannot be scored.`;
      if (Number.isNaN(value) || value < 0 || value > q.points) {
        return `The score for "${q.prompt}" must be between 0 and ${q.points}.`;
      }
    }
    return null;
  }

  async function save() {
    setError(null);
    setNotice(null);
    const problem = validate();
    if (problem) {
      setError(problem);
      return;
    }
    // Send only what the teacher changed, so untouched automatic scores are not turned into overrides.
    const answers: NonNullable<GradeRequest["answers"]> = [];
    for (const q of attempt.questions.filter((item) => item.answered)) {
      const draft = drafts[q.questionId];
      const score = draft.score.trim();
      const scoreChanged = score !== "" && score !== String(q.score ?? "");
      const feedbackChanged = draft.feedback !== (q.feedback ?? "");
      if (scoreChanged || feedbackChanged) {
        answers.push({
          questionId: q.questionId,
          ...(scoreChanged ? { score: Number(score) } : {}),
          ...(feedbackChanged ? { feedback: draft.feedback } : {}),
        });
      }
    }
    const request: GradeRequest = {
      ...(feedback !== (attempt.feedback ?? "") ? { feedback } : {}),
      ...(answers.length > 0 ? { answers } : {}),
    };
    if (request.feedback === undefined && request.answers === undefined) {
      setNotice("There are no changes to save.");
      return;
    }
    setBusy(true);
    try {
      const saved = await teacherApi.gradeAttempt(attempt.id, request);
      setAttempt(saved);
      setDrafts(initialDrafts(saved));
      setFeedback(saved.feedback ?? "");
      setNotice(
        saved.status === "graded"
          ? "Grade saved. The student can now see the result."
          : "Saved. Some answers still need a score before the student sees a result.",
      );
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  const statusLabel = attempt.status === "graded" ? "Graded" : "Waiting for grading";

  return (
    <form
      className="form"
      onSubmit={(event) => {
        event.preventDefault();
        void save();
      }}
    >
      <h1>
        {attempt.student.fullName} — attempt {attempt.attemptNumber}
      </h1>
      <p className="card-date">
        {attempt.student.email} · {statusLabel}
        {attempt.submittedAt && <> · Submitted {new Date(attempt.submittedAt).toLocaleString()}</>}
      </p>
      <p>
        <strong>
          Score {attempt.score === null ? "—" : attempt.score} / {attempt.maxScore}
        </strong>
      </p>

      {attempt.questions.map((q, index) => {
        const draft = drafts[q.questionId];
        const scoreId = `score-${q.questionId}`;
        const feedbackId = `feedback-${q.questionId}`;
        return (
          <fieldset key={q.questionId} className="question">
            <legend>
              {index + 1}. {q.prompt} <span className="card-date">({q.points} points)</span>
            </legend>
            <p>
              <strong>Answer:</strong>{" "}
              {q.mediaAssetId && q.fileName ? (
                <button type="button" className="button button--secondary" onClick={() => void openFile(q.mediaAssetId!)}>
                  Open {q.fileName}
                </button>
              ) : (
                describeAnswer(q)
              )}
            </p>
            {q.autoGraded && q.answered && (
              <p className="card-date">
                Graded automatically: {q.correct ? "correct" : "incorrect"}. You can override the score.
              </p>
            )}
            {q.answered ? (
              <>
                <div className="form-field">
                  <label htmlFor={scoreId}>Score (0 to {q.points})</label>
                  <input
                    id={scoreId}
                    type="number"
                    min={0}
                    max={q.points}
                    step="0.01"
                    inputMode="decimal"
                    value={draft.score}
                    onChange={(event) =>
                      setDrafts((current) => ({ ...current, [q.questionId]: { ...draft, score: event.target.value } }))
                    }
                  />
                </div>
                <div className="form-field">
                  <label htmlFor={feedbackId}>Feedback for this answer</label>
                  <textarea
                    id={feedbackId}
                    rows={2}
                    maxLength={5000}
                    value={draft.feedback}
                    onChange={(event) =>
                      setDrafts((current) => ({
                        ...current,
                        [q.questionId]: { ...draft, feedback: event.target.value },
                      }))
                    }
                  />
                </div>
              </>
            ) : (
              <p className="card-date">An unanswered question cannot be scored.</p>
            )}
          </fieldset>
        );
      })}

      <div className="form-field">
        <label htmlFor="attempt-feedback">Overall feedback</label>
        <textarea
          id="attempt-feedback"
          rows={3}
          maxLength={5000}
          value={feedback}
          onChange={(event) => setFeedback(event.target.value)}
        />
      </div>

      {error && <ErrorState message={error} />}
      {notice && <p role="status">{notice}</p>}
      <button type="submit" className="button button--primary" disabled={busy}>
        {busy ? "Saving…" : "Save grade"}
      </button>
    </form>
  );
}

export function TeacherGradingPage() {
  const { attemptId = "" } = useParams();
  const attempt = useFetch(() => teacherApi.getAttempt(attemptId), [attemptId]);

  return (
    <section>
      <p>
        <Link to={attempt.data ? `/teacher/assignments/${attempt.data.assignmentId}/submissions` : "/teacher"}>
          ← Back to submissions
        </Link>
      </p>
      {attempt.loading && <LoadingState label="Loading attempt…" />}
      {attempt.error && <ErrorState message={attempt.error} />}
      {attempt.data && <GradingForm key={attempt.data.id} initial={attempt.data} />}
    </section>
  );
}
