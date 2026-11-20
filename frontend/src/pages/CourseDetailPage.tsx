import { Link, useParams } from "react-router-dom";
import { coursesApi } from "../api/courses";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";
import { levelLabel } from "./levelLabel";

export function CourseDetailPage() {
  const { slug = "" } = useParams<{ slug: string }>();
  const { locale, t, plural, languageName } = useI18n();
  const { data: course, error, loading } = useFetch(() => coursesApi.getBySlug(slug, locale), [slug, locale]);

  usePageMeta(course ? { title: course.title, description: course.description } : error ? { title: t("courses.title"), noindex: true } : null);

  if (loading) return <LoadingState label={t("courses.loadingOne")} />;
  if (error) return <ErrorState message={error} />;
  if (!course) return null;

  return (
    <article>
      <h1>{course.title}</h1>
      <p>{course.description}</p>
      <dl className="card-meta">
        <div>
          <dt>{t("courses.level")}</dt>
          <dd>{levelLabel(course.level, t)}</dd>
        </div>
        <div>
          <dt>{t("courses.language")}</dt>
          <dd>{languageName(course.language)}</dd>
        </div>
        <div>
          <dt>{t("courses.duration")}</dt>
          <dd>{plural("weeks", course.durationWeeks)}</dd>
        </div>
      </dl>
      <h2>{t("courses.syllabus")}</h2>
      <ul>
        {course.syllabusHighlights.map((highlight) => (
          <li key={highlight}>{highlight}</li>
        ))}
      </ul>
      <Link to="/trial" className="button button--primary">
        {t("courses.ctaTrial")}
      </Link>
    </article>
  );
}
