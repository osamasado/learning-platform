import { Link, useParams } from "react-router-dom";
import { studentApi } from "../api/student";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { assignmentStatusLabel, lockReasonLabel, progressLabel } from "./lessonLabels";
import { ProgressBar } from "./ProgressBar";

export function StudentCoursePage() {
  const { courseId = "" } = useParams();
  const progress = useFetch(() => studentApi.getCourseProgress(courseId), [courseId]);
  const course = progress.data;
  const lessonTitles = new Map(course?.lessons.map((l) => [l.id, l.title]));

  return (
    <section>
      <p>
        <Link to="/student">← My courses</Link>
      </p>
      {progress.loading && <LoadingState label="Loading course progress…" />}
      {progress.error && <ErrorState message={progress.error} />}
      {course && (
        <>
          <h1>{course.title}</h1>
          <ProgressBar percent={course.percentComplete} label={`Progress in ${course.title}`} />
          <p className="card-date">
            {course.completedLessons} of {course.totalLessons} lessons completed
          </p>

          <section className="dashboard-section">
            <h2>Lessons</h2>
            {course.lessons.length === 0 && <EmptyState>This course has no lessons yet.</EmptyState>}
            {course.lessons.length > 0 && (
              <ol className="plain-list">
                {course.lessons.map((lesson) => (
                  <li key={lesson.id}>
                    {lesson.locked ? (
                      <strong>{lesson.title}</strong>
                    ) : (
                      <strong>
                        <Link to={`/student/lessons/${lesson.id}`}>{lesson.title}</Link>
                      </strong>
                    )}{" "}
                    <span className={lesson.locked ? "badge badge--locked" : "badge"}>
                      {lesson.locked ? lockReasonLabel(lesson.lockReason) : progressLabel(lesson.progressStatus)}
                    </span>
                    {lesson.startsAt && (
                      <span className="card-date"> · {new Date(lesson.startsAt).toLocaleString()}</span>
                    )}
                  </li>
                ))}
              </ol>
            )}
          </section>

          <section className="dashboard-section">
            <h2>Assignments</h2>
            {course.assignments.length === 0 && <EmptyState>No assignments are open yet.</EmptyState>}
            {course.assignments.length > 0 && (
              <div className="table-scroll">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Assignment</th>
                      <th scope="col">Lesson</th>
                      <th scope="col">Status</th>
                      <th scope="col">Score</th>
                      <th scope="col">Attempts</th>
                    </tr>
                  </thead>
                  <tbody>
                    {course.assignments.map((a) => (
                      <tr key={a.assignmentId}>
                        <td>
                          <Link to={`/student/assignments/${a.assignmentId}`}>{a.title}</Link>
                          {a.requiredToUnlock && <span className="card-date"> (required to unlock)</span>}
                        </td>
                        <td>{lessonTitles.get(a.lessonId) ?? ""}</td>
                        <td>{assignmentStatusLabel(a.status, a.passed)}</td>
                        <td>
                          {a.score === null ? "—" : `${a.score} / ${a.maxScore}`}
                          <span className="card-date"> (pass: {a.passPercentage}%)</span>
                        </td>
                        <td>
                          {a.attemptsUsed} / {a.maxAttempts}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </section>
  );
}
