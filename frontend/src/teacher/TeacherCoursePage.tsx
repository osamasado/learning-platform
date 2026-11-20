import { Link, useParams } from "react-router-dom";
import { teacherApi } from "../api/teacher";
import type { TeacherLesson } from "../api/types";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

function LessonAssignments({ lesson }: { lesson: TeacherLesson }) {
  const assignments = useFetch(() => teacherApi.listLessonAssignments(lesson.id), [lesson.id]);

  return (
    <li>
      <strong>
        {lesson.sequenceNumber}. {lesson.title}
      </strong>
      {assignments.loading && <LoadingState label="Loading assignments…" />}
      {assignments.error && <ErrorState message={assignments.error} />}
      {assignments.data?.length === 0 && <div className="card-date">No assignments.</div>}
      {assignments.data && assignments.data.length > 0 && (
        <ul className="plain-list">
          {assignments.data.map((assignment) => (
            <li key={assignment.id}>
              {assignment.title} <span className="badge">{assignment.status}</span>{" "}
              {assignment.status === "published" && (
                <Link to={`/teacher/assignments/${assignment.id}/submissions`}>
                  Submissions<span className="visually-hidden"> for {assignment.title}</span>
                </Link>
              )}
            </li>
          ))}
        </ul>
      )}
    </li>
  );
}

export function TeacherCoursePage() {
  const { courseId = "" } = useParams();
  const progress = useFetch(() => teacherApi.getCourseProgress(courseId), [courseId]);
  const lessons = useFetch(() => teacherApi.listLessons(courseId), [courseId]);
  const course = progress.data;

  return (
    <section>
      <p>
        <Link to="/teacher">← Dashboard</Link>
      </p>
      {progress.loading && <LoadingState label="Loading course…" />}
      {progress.error && <ErrorState message={progress.error} />}
      {course && (
        <>
          <h1>{course.title}</h1>
          <p className="card-date">
            {course.totalLessons} lessons · {course.requiredAssignments} required assignments
          </p>

          <section className="dashboard-section">
            <h2>Students</h2>
            {course.students.length === 0 && <EmptyState>No student is actively enrolled yet.</EmptyState>}
            {course.students.length > 0 && (
              <div className="table-scroll">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th scope="col">Student</th>
                      <th scope="col">Lessons completed</th>
                      <th scope="col">Required assignments passed</th>
                      <th scope="col">Last activity</th>
                    </tr>
                  </thead>
                  <tbody>
                    {course.students.map((student) => (
                      <tr key={student.studentId}>
                        <td>
                          {student.fullName} <span className="card-date">({student.email})</span>
                        </td>
                        <td>
                          {student.completedLessons} / {course.totalLessons} ({student.percentComplete}%)
                        </td>
                        <td>
                          {student.requiredAssignmentsPassed} / {course.requiredAssignments}
                        </td>
                        <td>{student.lastActivityAt ? new Date(student.lastActivityAt).toLocaleString() : "—"}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="dashboard-section">
            <h2>Lessons and assignments</h2>
            {lessons.loading && <LoadingState label="Loading lessons…" />}
            {lessons.error && <ErrorState message={lessons.error} />}
            {lessons.data?.length === 0 && <EmptyState>This course has no lessons yet.</EmptyState>}
            {lessons.data && lessons.data.length > 0 && (
              <ul className="plain-list">
                {lessons.data.map((lesson) => (
                  <LessonAssignments key={lesson.id} lesson={lesson} />
                ))}
              </ul>
            )}
          </section>
        </>
      )}
    </section>
  );
}
