import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ApiError } from "../api/client";
import { studentApi } from "../api/student";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { LessonContentItem } from "./LessonContentItem";
import { lockReasonLabel } from "./lessonLabels";
import { safeHttpUrl } from "./safeUrl";

export function StudentLessonPage() {
  const { lessonId = "" } = useParams();
  const [reloadKey, setReloadKey] = useState(0);
  const lesson = useFetch(() => studentApi.getLesson(lessonId), [lessonId, reloadKey]);
  const assignments = useFetch(() => studentApi.listLessonAssignments(lessonId), [lessonId, reloadKey]);
  const [completing, setCompleting] = useState(false);
  const [completeError, setCompleteError] = useState<string | null>(null);

  async function complete() {
    setCompleting(true);
    setCompleteError(null);
    try {
      await studentApi.completeLesson(lessonId);
      setReloadKey((key) => key + 1);
    } catch (err) {
      setCompleteError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setCompleting(false);
    }
  }

  const detail = lesson.data;
  const backTo = detail ? `/student/courses/${detail.lesson.courseId}` : "/student";
  const meetingUrl = safeHttpUrl(detail?.meetingUrl);

  return (
    <section>
      <p>
        <Link to={backTo}>← {detail ? "Back to course" : "My courses"}</Link>
      </p>
      {lesson.loading && <LoadingState label="Loading lesson…" />}
      {lesson.error && (
        <>
          <h1>Lesson unavailable</h1>
          <ErrorState message={lesson.errorReason ? lockReasonLabel(lesson.errorReason) : lesson.error} />
        </>
      )}
      {detail && (
        <>
          <h1>{detail.lesson.title}</h1>
          {detail.lesson.description && <p>{detail.lesson.description}</p>}
          {detail.lesson.startsAt && (
            <p className="card-date">Scheduled: {new Date(detail.lesson.startsAt).toLocaleString()}</p>
          )}
          {meetingUrl && (
            <p>
              <a className="button button--primary" href={meetingUrl} target="_blank" rel="noopener noreferrer">
                Join live lesson
              </a>
            </p>
          )}

          <section className="dashboard-section">
            <h2>Lesson content</h2>
            {detail.contents.length === 0 && <EmptyState>This lesson has no content yet.</EmptyState>}
            {detail.contents.length > 0 && (
              <ul className="plain-list">
                {detail.contents.map((content) => (
                  <LessonContentItem key={content.id} content={content} />
                ))}
              </ul>
            )}
          </section>

          <section className="dashboard-section">
            <h2>Assignments</h2>
            {assignments.loading && <LoadingState label="Loading assignments…" />}
            {assignments.error && <ErrorState message={assignments.error} />}
            {assignments.data?.length === 0 && <EmptyState>This lesson has no assignments.</EmptyState>}
            {assignments.data && assignments.data.length > 0 && (
              <ul className="plain-list">
                {assignments.data.map((a) => (
                  <li key={a.id}>
                    <strong>
                      <Link to={`/student/assignments/${a.id}`}>{a.title}</Link>
                    </strong>
                    {a.requiredToUnlock && <span className="card-date"> (required to unlock the next lesson)</span>}
                    <div className="card-date">
                      {a.dueAt && <>Due {new Date(a.dueAt).toLocaleString()} · </>}
                      Attempts {a.attemptsUsed} / {a.maxAttempts} · Pass mark {a.passPercentage}%
                      {a.score !== null && <> · Score {a.score} / {a.maxScore}</>}
                      {a.passed && " · Passed"}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="dashboard-section">
            {detail.lesson.progressStatus === "completed" ? (
              <p role="status">
                <span className="badge">Completed</span> You have completed this lesson.
              </p>
            ) : (
              <>
                <button type="button" className="button button--primary" onClick={complete} disabled={completing}>
                  {completing ? "Saving…" : "Mark lesson as completed"}
                </button>
                {completeError && <ErrorState message={completeError} />}
              </>
            )}
          </section>
        </>
      )}
    </section>
  );
}
