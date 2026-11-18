import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { API_BASE_URL, ApiError } from "../api/client";
import { studentApi } from "../api/student";
import type { Attempt } from "../api/types";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { AttemptForm } from "./AttemptForm";
import { AttemptResult } from "./AttemptResult";

export function StudentAssignmentPage() {
  const { assignmentId = "" } = useParams();
  const [reloadKey, setReloadKey] = useState(0);
  const assignment = useFetch(() => studentApi.getAssignment(assignmentId), [assignmentId, reloadKey]);
  const attempts = useFetch(() => studentApi.listAttempts(assignmentId), [assignmentId, reloadKey]);
  const [active, setActive] = useState<Attempt | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [starting, setStarting] = useState(false);
  // "Now" as of opening the page; the server enforces the due date anyway and answers with an error.
  const [loadedAt] = useState(() => Date.now());

  async function start() {
    setStarting(true);
    setActionError(null);
    try {
      setActive(await studentApi.startAttempt(assignmentId));
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setStarting(false);
    }
  }

  async function openFile(mediaAssetId: string) {
    setActionError(null);
    try {
      const signed = await studentApi.signedMediaUrl(mediaAssetId);
      // The file is served as an attachment, so this downloads it and keeps the page open.
      window.location.assign(`${API_BASE_URL}${signed.url}`);
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  const a = assignment.data;
  const finished = (attempts.data ?? []).filter((t) => t.status !== "in_progress");
  const open = (attempts.data ?? []).find((t) => t.status === "in_progress");
  const pastDue = a?.dueAt ? new Date(a.dueAt).getTime() <= loadedAt : false;
  const attemptsLeft = a ? a.maxAttempts - a.attemptsUsed : 0;

  return (
    <section>
      <p>
        <Link to={a ? `/student/lessons/${a.lessonId}` : "/student"}>← {a ? "Back to lesson" : "My courses"}</Link>
      </p>
      {assignment.loading && <LoadingState label="Loading assignment…" />}
      {assignment.error && (
        <>
          <h1>Assignment unavailable</h1>
          <ErrorState message={assignment.error} />
        </>
      )}
      {a && (
        <>
          <h1>{a.title}</h1>
          {a.instructions && <p className="lesson-text">{a.instructions}</p>}
          <p className="card-date">
            {a.dueAt && <>Due {new Date(a.dueAt).toLocaleString()} · </>}
            Attempts {a.attemptsUsed} / {a.maxAttempts} · {a.maxScore} points · Pass mark {a.passPercentage}%
            {a.score !== null && <> · Your result {a.score} / {a.maxScore}</>}
          </p>
          {a.passed && (
            <p role="status">
              <span className="badge">Passed</span>
            </p>
          )}

          {actionError && <ErrorState message={actionError} />}

          <section className="dashboard-section">
            <h2>Your attempt</h2>
            {attempts.loading && <LoadingState label="Loading your attempts…" />}
            {attempts.error && <ErrorState message={attempts.error} />}
            {attempts.data && active && (
              <AttemptForm
                key={active.id}
                initial={active}
                questions={a.questions}
                onOpenFile={openFile}
                onSubmitted={() => {
                  setActive(null);
                  setReloadKey((key) => key + 1);
                }}
              />
            )}
            {attempts.data && !active && (
              <>
                {open ? (
                  <p>
                    <button type="button" className="button button--primary" disabled={starting} onClick={start}>
                      Continue attempt {open.attemptNumber}
                    </button>
                  </p>
                ) : pastDue ? (
                  <EmptyState>The due date for this assignment has passed.</EmptyState>
                ) : attemptsLeft <= 0 ? (
                  <EmptyState>You have used all {a.maxAttempts} attempts.</EmptyState>
                ) : a.questions.length === 0 ? (
                  <EmptyState>This assignment has no questions yet.</EmptyState>
                ) : (
                  <p>
                    <button type="button" className="button button--primary" disabled={starting} onClick={start}>
                      {starting ? "Starting…" : `Start attempt ${a.attemptsUsed + 1}`}
                    </button>{" "}
                    <span className="card-date">
                      {attemptsLeft} {attemptsLeft === 1 ? "attempt" : "attempts"} left
                    </span>
                  </p>
                )}
              </>
            )}
          </section>

          {finished.length > 0 && (
            <section className="dashboard-section">
              <h2>Results</h2>
              {[...finished].reverse().map((attempt) => (
                <AttemptResult key={attempt.id} attempt={attempt} questions={a.questions} onOpenFile={openFile} />
              ))}
            </section>
          )}
        </>
      )}
    </section>
  );
}
