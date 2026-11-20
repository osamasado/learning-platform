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
  const courses = dashboard.data?.courses;

  return (
    <section>
      <h1>Teacher dashboard</h1>

      {dashboard.data && courses && (
        <dl className="stat-grid" aria-label="Summary">
          <div className="stat-card">
            <dt>Active courses</dt>
            <dd>{courses.length}</dd>
          </div>
          <div className="stat-card">
            <dt>Student enrolments</dt>
            <dd>{courses.reduce((sum, course) => sum + course.activeStudents, 0)}</dd>
          </div>
          <div className="stat-card">
            <dt>Assignments to grade</dt>
            <dd>{dashboard.data.pendingGradingTotal}</dd>
          </div>
          <div className="stat-card">
            <dt>Lessons today</dt>
            <dd>{lessonsToday.data ? lessonsToday.data.length : "—"}</dd>
          </div>
        </dl>
      )}

      <section className="dashboard-section">
        <h2>Today&apos;s lessons</h2>
        {lessonsToday.loading && <LoadingState label="Loading today's lessons…" />}
        {lessonsToday.error && <ErrorState message={lessonsToday.error} />}
        {lessonsToday.data?.length === 0 && <EmptyState>You have no lessons scheduled today.</EmptyState>}
        {lessonsToday.data && lessonsToday.data.length > 0 && (
          <ul className="timeline">
            {lessonsToday.data.map((lesson) => (
              <li key={lesson.id} className="timeline__item">
                <time className="timeline__time" dateTime={lesson.startsAt}>
                  {new Date(lesson.startsAt).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" })}
                </time>
                <span className="timeline__title">
                  {lesson.title} <span className="card-date">· {lesson.courseSlug}</span>
                </span>
                {lesson.status === "cancelled" && <span className="badge badge--danger">Cancelled</span>}
                {lesson.status === "draft" && <span className="badge">Draft</span>}
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="dashboard-section">
        <h2>Assigned courses</h2>
        {dashboard.loading && <LoadingState label="Loading your courses…" />}
        {dashboard.error && <ErrorState message={dashboard.error} />}
        {courses?.length === 0 && <EmptyState>You are not assigned to any course yet.</EmptyState>}
        {courses && courses.length > 0 && (
          <div className="table-scroll">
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
                {courses.map((course) => (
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
          </div>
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
            <div className="table-scroll">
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
                        <Link to={`/teacher/attempts/${item.attemptId}`} className="button button--primary button--small">
                          Grade<span className="visually-hidden"> {item.student.fullName}&apos;s attempt</span>
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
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
