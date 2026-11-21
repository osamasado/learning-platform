import { useMemo, useState } from "react";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import type { AdminCourse } from "../api/types";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { AdminCourseForm } from "./AdminCourseForm";

const statusOptions = [
  { value: "", label: "All statuses" },
  { value: "draft", label: "Draft" },
  { value: "published", label: "Published" },
];

function toRequest(course: AdminCourse, status: string) {
  return {
    slug: course.slug,
    status,
    level: course.level,
    language: course.language,
    durationWeeks: course.durationWeeks,
    syllabusHighlights: course.syllabusHighlights,
    translations: course.translations,
  };
}

export function AdminCoursesPage() {
  const [reloadKey, setReloadKey] = useState(0);
  const { data: courses, error, loading } = useFetch(() => adminApi.listCourses(), [reloadKey]);
  const [status, setStatus] = useState("");
  // undefined = form closed, null = creating, otherwise the course being edited.
  const [editing, setEditing] = useState<AdminCourse | null | undefined>(undefined);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const filteredCourses = useMemo(
    () => (courses ?? []).filter((course) => !status || course.status === status),
    [courses, status],
  );

  function reload(message: string) {
    setNotice(message);
    setActionError(null);
    setEditing(undefined);
    setConfirmDeleteId(null);
    setReloadKey((key) => key + 1);
  }

  async function run(action: () => Promise<unknown>, message: string) {
    try {
      await action();
      reload(message);
    } catch (err) {
      setNotice(null);
      setActionError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  return (
    <section>
      <div className="page-toolbar">
        <h1>Courses</h1>
        <button type="button" className="button button--primary" onClick={() => { setEditing(null); setNotice(null); }}>
          New course
        </button>
      </div>

      {notice && <p role="status" className="success-state">{notice}</p>}
      {actionError && <ErrorState message={actionError} />}

      {editing !== undefined && (
        <AdminCourseForm
          key={editing?.id ?? "new"}
          course={editing}
          onSaved={reload}
          onCancel={() => setEditing(undefined)}
        />
      )}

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
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Slug</th>
                <th scope="col">Status</th>
                <th scope="col">Level</th>
                <th scope="col">Language</th>
                <th scope="col">Duration (weeks)</th>
                <th scope="col">Actions</th>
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
                  <td>
                    <div className="row-actions">
                      <button type="button" className="button button--secondary button--small"
                        onClick={() => { setEditing(course); setNotice(null); }}
                        aria-label={`Edit ${course.slug}`}>Edit</button>
                      {course.status === "draft" ? (
                        <button type="button" className="button button--secondary button--small"
                          onClick={() => run(() => adminApi.updateCourse(course.id, toRequest(course, "published")),
                            `Published “${course.slug}”.`)}
                          aria-label={`Publish ${course.slug}`}>Publish</button>
                      ) : (
                        <button type="button" className="button button--secondary button--small"
                          onClick={() => run(() => adminApi.updateCourse(course.id, toRequest(course, "draft")),
                            `Moved “${course.slug}” back to draft.`)}
                          aria-label={`Unpublish ${course.slug}`}>Unpublish</button>
                      )}
                      {course.status === "draft" &&
                        (confirmDeleteId === course.id ? (
                          <>
                            <button type="button" className="button button--danger-solid button--small row-actions__danger"
                              onClick={() => run(() => adminApi.deleteCourse(course.id), `Deleted “${course.slug}”.`)}
                              aria-label={`Confirm delete ${course.slug}`}>Confirm delete</button>
                            <button type="button" className="button button--secondary button--small"
                              onClick={() => setConfirmDeleteId(null)}>Cancel</button>
                          </>
                        ) : (
                          <button type="button" className="button button--danger button--small row-actions__danger"
                            onClick={() => setConfirmDeleteId(course.id)}
                            aria-label={`Delete ${course.slug}`}>Delete</button>
                        ))}
                    </div>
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
