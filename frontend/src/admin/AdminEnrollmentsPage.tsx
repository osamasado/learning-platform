import { useMemo, useState } from "react";
import { adminApi } from "../api/admin";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

const statusOptions = [
  { value: "", label: "All statuses" },
  { value: "pending_payment", label: "Pending payment" },
  { value: "active", label: "Active" },
  { value: "cancelled", label: "Cancelled" },
];

export function AdminEnrollmentsPage() {
  const { data: enrollments, error, loading } = useFetch(() => adminApi.listEnrollments(), []);
  const [status, setStatus] = useState("");

  const filteredEnrollments = useMemo(
    () => (enrollments ?? []).filter((enrollment) => !status || enrollment.status === status),
    [enrollments, status],
  );

  return (
    <section>
      <h1>Enrollments</h1>
      <div className="form-field filter-field">
        <label htmlFor="enrollment-status-filter">Filter by status</label>
        <select id="enrollment-status-filter" value={status} onChange={(event) => setStatus(event.target.value)}>
          {statusOptions.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      {loading && <LoadingState label="Loading enrollments…" />}
      {error && <ErrorState message={error} />}
      {!loading && !error && filteredEnrollments.length === 0 && (
        <EmptyState>No enrollments match this filter.</EmptyState>
      )}

      {!loading && !error && filteredEnrollments.length > 0 && (
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Course</th>
                <th scope="col">Student</th>
                <th scope="col">Status</th>
                <th scope="col">Enrolled at</th>
                <th scope="col">Activated at</th>
              </tr>
            </thead>
            <tbody>
              {filteredEnrollments.map((enrollment) => (
                <tr key={enrollment.id}>
                  <td>{enrollment.courseSlug}</td>
                  <td>
                    {enrollment.studentFullName} ({enrollment.studentEmail})
                  </td>
                  <td>{enrollment.status}</td>
                  <td>{new Date(enrollment.enrolledAt).toLocaleString()}</td>
                  <td>{enrollment.activatedAt ? new Date(enrollment.activatedAt).toLocaleString() : "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
