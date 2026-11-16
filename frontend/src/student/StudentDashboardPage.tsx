import { Link } from "react-router-dom";
import { studentApi } from "../api/student";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { ProgressBar } from "./ProgressBar";

export function StudentDashboardPage() {
  const courses = useFetch(() => studentApi.listCourses(), []);

  return (
    <section>
      <h1>My courses</h1>
      {courses.loading && <LoadingState label="Loading your courses…" />}
      {courses.error && <ErrorState message={courses.error} />}
      {courses.data?.length === 0 && (
        <EmptyState>You are not enrolled in an active course yet. Your courses appear here once you are enrolled.</EmptyState>
      )}
      {courses.data && courses.data.length > 0 && (
        <ul className="card-grid plain-list">
          {courses.data.map((course) => (
            <li key={course.courseId} className="card">
              <h2>
                <Link to={`/student/courses/${course.courseId}`}>{course.title}</Link>
              </h2>
              <ProgressBar percent={course.percentComplete} label={`Progress in ${course.title}`} />
              <p className="card-date">
                {course.completedLessons} of {course.totalLessons} lessons completed
              </p>
              <p>
                {course.nextLesson ? (
                  <>
                    <strong>Next lesson:</strong>{" "}
                    <Link to={`/student/lessons/${course.nextLesson.id}`}>{course.nextLesson.title}</Link>
                  </>
                ) : course.totalLessons > 0 && course.completedLessons === course.totalLessons ? (
                  "You have completed every lesson."
                ) : (
                  "No lesson is open right now."
                )}
              </p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
