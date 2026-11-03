import { useMemo, useState } from "react";
import { adminApi } from "../api/admin";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

const statusOptions = [
  { value: "", label: "All statuses" },
  { value: "draft", label: "Draft" },
  { value: "published", label: "Published" },
];

export function AdminCoursesPage() {
  const { data: courses, error, loading } = useFetch(() => adminApi.listCourses(), []);
  const [status, setStatus] = useState("");

  const filteredCourses = useMemo(
    () => (courses ?? []).filter((course) => !status || course.status === status),
    [courses, status],
  );

  return (
    <section>
      <h1>Courses</h1>
      <div className="form-field filter-field">
        <label htmlFor="status-filter">Filter by status</label>
        <select id="status-filter" value={status} onChange={(event) => setStatus(event.target.value)}>
          {statusOptions.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      {loading && <LoadingState label="Loading courses…" />}
      {error && <ErrorState message={error} />}
      {!loading && !error && filteredCourses.length === 0 && (
        <EmptyState>No courses match this filter.</EmptyState>
      )}

      {!loading && !error && filteredCourses.length > 0 && (
        <table className="data-table">
          <thead>
            <tr>
              <th scope="col">Slug</th>
              <th scope="col">Status</th>
              <th scope="col">Level</th>
              <th scope="col">Language</th>
              <th scope="col">Duration (weeks)</th>
            </tr>
          </thead>
          <tbody>
            {filteredCourses.map((course) => (
              <tr key={course.id}>
                <td>{course.slug}</td>
                <td>{course.status}</td>
                <td>{course.level}</td>
                <td>{course.language}</td>
                <td>{course.durationWeeks}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}
