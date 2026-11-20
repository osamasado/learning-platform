import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { teacherApi } from "../api/teacher";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

type Filter = "all" | "submitted" | "graded";

export function TeacherSubmissionsPage() {
  const { assignmentId = "" } = useParams();
  const [filter, setFilter] = useState<Filter>("submitted");
  const submissions = useFetch(
    () => teacherApi.listSubmissions(assignmentId, filter === "all" ? undefined : filter),
    [assignmentId, filter],
  );

  return (
    <section>
      <p>
        <Link to="/teacher">← Dashboard</Link>
      </p>
      <h1>Submissions</h1>

      <div className="form-field">
        <label htmlFor="submission-filter">Show</label>
        <select id="submission-filter" value={filter} onChange={(event) => setFilter(event.target.value as Filter)}>
          <option value="submitted">Waiting for grading</option>
          <option value="graded">Graded</option>
          <option value="all">All submissions</option>
        </select>
      </div>

      {submissions.loading && <LoadingState label="Loading submissions…" />}
      {submissions.error && <ErrorState message={submissions.error} />}
      {submissions.data?.length === 0 && <EmptyState>No submissions to show.</EmptyState>}
      {submissions.data && submissions.data.length > 0 && (
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Student</th>
                <th scope="col">Attempt</th>
                <th scope="col">Status</th>
                <th scope="col">Score</th>
                <th scope="col">Submitted</th>
                <th scope="col">
                  <span className="visually-hidden">Action</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {submissions.data.map((item) => (
                <tr key={item.attemptId}>
                  <td>
                    {item.student.fullName} <span className="card-date">({item.student.email})</span>
                  </td>
                  <td>{item.attemptNumber}</td>
                  <td>
                    {item.status === "graded" ? "Graded" : `Waiting (${item.pendingAnswers} to score)`}
                  </td>
                  <td>{item.score === null ? "—" : `${item.score} / ${item.maxScore}`}</td>
                  <td>{item.submittedAt ? new Date(item.submittedAt).toLocaleString() : "—"}</td>
                  <td>
                    <Link to={`/teacher/attempts/${item.attemptId}`}>
                      {item.status === "graded" ? "Review" : "Grade"}
                      <span className="visually-hidden"> {item.student.fullName}&apos;s attempt</span>
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
