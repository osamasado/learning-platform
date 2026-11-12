import { useState } from "react";
import { teacherApi } from "../api/teacher";
import { useFetch } from "../api/useFetch";
import { addDays, startOfDay } from "../calendar/dateRange";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

/**
 * Today's lessons and assigned courses are live (#49). Pending grading stays a deliberate empty
 * state until assignments and grading exist in Phase 5.
 */
export function TeacherDashboardPage() {
  const [todayStart] = useState(() => startOfDay(new Date()));
  const lessonsToday = useFetch(
    () => teacherApi.listCalendarLessons(todayStart.toISOString(), addDays(todayStart, 1).toISOString()),
    [todayStart.getTime()],
  );
  const courses = useFetch(() => teacherApi.listCourses(), []);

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
        {courses.loading && <LoadingState label="Loading your courses…" />}
        {courses.error && <ErrorState message={courses.error} />}
        {courses.data?.length === 0 && <EmptyState>You are not assigned to any course yet.</EmptyState>}
        {courses.data && courses.data.length > 0 && (
          <ul className="plain-list">
            {courses.data.map((course) => (
              <li key={course.id}>
                <strong>{course.title}</strong> · {course.level} · {course.durationWeeks} weeks
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="dashboard-section">
        <h2>Pending grading</h2>
        <EmptyState>Assignments and grading are coming in Phase 5.</EmptyState>
      </section>
    </section>
  );
}
