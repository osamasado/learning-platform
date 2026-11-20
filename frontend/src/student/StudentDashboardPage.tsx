import { ArrowRight, CheckCircle2, PlayCircle } from "lucide-react";
import { Link } from "react-router-dom";
import { studentApi } from "../api/student";
import type { StudentCourseSummary } from "../api/types";
import { useFetch } from "../api/useFetch";
import { useAuth } from "../auth/AuthContext";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { ProgressBar } from "./ProgressBar";

function isFinished(course: StudentCourseSummary) {
  return course.totalLessons > 0 && course.completedLessons === course.totalLessons;
}

export function StudentDashboardPage() {
  const { user } = useAuth();
  const courses = useFetch(() => studentApi.listCourses(), []);
  const resumable = courses.data?.find((course) => course.nextLesson) ?? null;
  const firstName = user?.fullName.split(" ")[0];

  return (
    <section>
      <h1>{firstName ? `Welcome back, ${firstName}` : "Welcome back"}</h1>
      {courses.loading && <LoadingState label="Loading your courses…" />}
      {courses.error && <ErrorState message={courses.error} />}
      {courses.data?.length === 0 && (
        <EmptyState>
          You are not enrolled in an active course yet. Your courses appear here once you are enrolled.
        </EmptyState>
      )}

      {resumable?.nextLesson && (
        <section className="continue-card" aria-labelledby="continue-heading">
          <div>
            <h2 id="continue-heading">Continue learning</h2>
            <p className="continue-card__course">{resumable.title}</p>
            <p className="continue-card__lesson">
              <span className="visually-hidden">Next lesson: </span>
              {resumable.nextLesson.title}
            </p>
          </div>
          <Link to={`/student/lessons/${resumable.nextLesson.id}`} className="button continue-card__button">
            Continue
            <ArrowRight aria-hidden="true" size={18} className="icon-directional" />
          </Link>
        </section>
      )}

      {courses.data && courses.data.length > 0 && (
        <section className="dashboard-section" aria-labelledby="my-courses-heading">
          <h2 id="my-courses-heading">My courses</h2>
          <ul className="card-grid plain-list">
            {courses.data.map((course) => (
              <li key={course.courseId} className="card course-progress-card">
                <h3>
                  <Link to={`/student/courses/${course.courseId}`}>{course.title}</Link>
                </h3>
                <ProgressBar percent={course.percentComplete} label={`Progress in ${course.title}`} />
                <p className="course-progress-card__count">
                  {course.completedLessons} of {course.totalLessons} lessons completed
                </p>
                <p className="course-progress-card__status">
                  {course.nextLesson ? (
                    <>
                      <PlayCircle aria-hidden="true" size={18} />
                      <span>
                        Next: <Link to={`/student/lessons/${course.nextLesson.id}`}>{course.nextLesson.title}</Link>
                      </span>
                    </>
                  ) : isFinished(course) ? (
                    <>
                      <CheckCircle2 aria-hidden="true" size={18} />
                      <span>You have completed every lesson.</span>
                    </>
                  ) : (
                    <span>No lesson is open right now.</span>
                  )}
                </p>
              </li>
            ))}
          </ul>
        </section>
      )}
    </section>
  );
}
