import { Link } from "react-router-dom";
import { coursesApi } from "../api/courses";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

export function CoursesPage() {
  const { data: courses, error, loading } = useFetch(() => coursesApi.list(), []);

  if (loading) return <LoadingState label="Loading courses…" />;
  if (error) return <ErrorState message={error} />;
  if (!courses || courses.length === 0) {
    return <EmptyState>No courses are published yet. Check back soon.</EmptyState>;
  }

  return (
    <section>
      <h1>Courses</h1>
      <ul className="card-grid">
        {courses.map((course) => (
          <li key={course.slug} className="card">
            <h2>
              <Link to={`/courses/${course.slug}`}>{course.title}</Link>
            </h2>
            <p>{course.description}</p>
            <dl className="card-meta">
              <div>
                <dt>Level</dt>
                <dd>{course.level}</dd>
              </div>
              <div>
                <dt>Duration</dt>
                <dd>{course.durationWeeks} weeks</dd>
              </div>
            </dl>
          </li>
        ))}
      </ul>
    </section>
  );
}
