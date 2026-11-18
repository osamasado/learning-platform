import { useState } from "react";
import { Link } from "react-router-dom";
import { teacherApi } from "../api/teacher";
import { useFetch } from "../api/useFetch";
import { addDays, startOfDay } from "../calendar/dateRange";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

/** Today's lessons, assigned courses with student progress, and the attempts waiting for grading. */
export function TeacherDashboardPage() {
  const [todayStart] = useState(() => startOfDay(new Date()));
  const lessonsToday = useFetch(
    () => teacherApi.listCalendarLessons(todayStart.toISOString(), addDays(todayStart, 1).toISOString()),
    [todayStart.getTime()],
  );
  const dashboard = useFetch(() => teacherApi.getDashboard(), []);

  return (
    <section>
      <h1>Teacher dashboard</h1>

      <section className="dashboard-section">
        <h2>Today&apos;s lessons</h2>
        {lessonsToday.loading && <LoadingState label="Loading today's lessons…" />}
        {lessonsToday.error && <ErrorState message={lessonsToday.error} />}
        {lessonsToday.data?.length === 0 && <EmptyState>You have no lessons scheduled today.</EmptyState>}
        {lessonsToday.data && lessonsToday.data.length > 0 && (
          <ul className="plain-list">
            {lessonsToday.data.map((lesson) => (
              <li key={lesson.id}>
                <strong>
                  {new Date(lesson.startsAt).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" })}
                </strong>{" "}
                {lesson.title} · {lesson.courseSlug}
                {lesson.status === "cancelled" && " (Cancelled)"}
                {lesson.status === "draft" && " (Draft)"}
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="dashboard-section">
        <h2>Assigned courses</h2>
        {dashboard.loading && <LoadingState label="Loading your courses…" />}
        {dashboard.error && <ErrorState message={dashboard.error} />}
        {dashboard.data?.courses.length === 0 && <EmptyState>You are not assigned to any course yet.</EmptyState>}
        {dashboard.data && dashboard.data.courses.length > 0 && (
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Course</th>
                <th scope="col">Students</th>
                <th scope="col">Lessons</th>
                <th scope="col">Average completion</th>
                <th scope="col">Waiting for grading</th>
              </tr>
            </thead>
            <tbody>
              {dashboard.data.courses.map((course) => (
                <tr key={course.courseId}>
                  <td>
                    <Link to={`/teacher/courses/${course.courseId}`}>{course.title}</Link>
                  </td>
                  <td>{course.activeStudents}</td>
                  <td>{course.lessons}</td>
                  <td>{course.averageCompletionPercent}%</td>
                  <td>{course.pendingGrading}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section className="dashboard-section">
        <h2>
          Pending grading
          {dashboard.data && dashboard.data.pendingGradingTotal > 0 && ` (${dashboard.data.pendingGradingTotal})`}
        </h2>
        {dashboard.data?.pendingSubmissions.length === 0 && <EmptyState>Nothing is waiting for grading.</EmptyState>}
        {dashboard.data && dashboard.data.pendingSubmissions.length > 0 && (
          <>
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Student</th>
                  <th scope="col">Assignment</th>
                  <th scope="col">Attempt</th>
                  <th scope="col">Submitted</th>
                  <th scope="col">
                    <span className="visually-hidden">Action</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {dashboard.data.pendingSubmissions.map((item) => (
                  <tr key={item.attemptId}>
                    <td>{item.student.fullName}</td>
                    <td>{item.assignmentTitle}</td>
                    <td>{item.attemptNumber}</td>
                    <td>{item.submittedAt ? new Date(item.submittedAt).toLocaleString() : "—"}</td>
                    <td>
                      <Link to={`/teacher/attempts/${item.attemptId}`}>
                        Grade<span className="visually-hidden"> {item.student.fullName}&apos;s attempt</span>
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {dashboard.data.pendingGradingTotal > dashboard.data.pendingSubmissions.length && (
              <p className="card-date">
                Showing the oldest {dashboard.data.pendingSubmissions.length} of {dashboard.data.pendingGradingTotal}.
                Open a course to see the rest per assignment.
              </p>
            )}
          </>
        )}
      </section>
    </section>
  );
}
