import { Link, useParams } from "react-router-dom";
import { coursesApi } from "../api/courses";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";

export function CourseDetailPage() {
  const { slug = "" } = useParams<{ slug: string }>();
  const { data: course, error, loading } = useFetch(() => coursesApi.getBySlug(slug), [slug]);

  if (loading) return <LoadingState label="Loading course…" />;
  if (error) return <ErrorState message={error} />;
  if (!course) return null;

  return (
    <article>
      <h1>{course.title}</h1>
      <p>{course.description}</p>
      <dl className="card-meta">
        <div>
          <dt>Level</dt>
          <dd>{course.level}</dd>
        </div>
        <div>
          <dt>Language</dt>
          <dd>{course.language}</dd>
        </div>
        <div>
          <dt>Duration</dt>
          <dd>{course.durationWeeks} weeks</dd>
        </div>
      </dl>
      <h2>What you'll cover</h2>
      <ul>
        {course.syllabusHighlights.map((highlight) => (
          <li key={highlight}>{highlight}</li>
        ))}
      </ul>
      <Link to="/trial" className="button button--primary">
        Book a free trial for this course
      </Link>
    </article>
  );
}
