import { Link } from "react-router-dom";
import { coursesApi } from "../api/courses";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";
import { levelLabel } from "./levelLabel";

export function CoursesPage() {
  const { locale, t, plural } = useI18n();
  usePageMeta({ title: t("courses.title"), description: t("meta.courses") });
  const { data: courses, error, loading } = useFetch(() => coursesApi.list(locale), [locale]);

  if (loading) return <LoadingState label={t("courses.loading")} />;
  if (error) return <ErrorState message={error} />;
  if (!courses || courses.length === 0) {
    return <EmptyState>{t("courses.empty")}</EmptyState>;
  }

  return (
    <section>
      <h1>{t("courses.title")}</h1>
      <ul className="card-grid">
        {courses.map((course) => (
          <li key={course.slug} className="card">
            <h2>
              <Link to={`/courses/${course.slug}`}>{course.title}</Link>
            </h2>
            <p>{course.description}</p>
            <dl className="card-meta">
              <div>
                <dt>{t("courses.level")}</dt>
                <dd>{levelLabel(course.level, t)}</dd>
              </div>
              <div>
                <dt>{t("courses.duration")}</dt>
                <dd>{plural("weeks", course.durationWeeks)}</dd>
              </div>
            </dl>
          </li>
        ))}
      </ul>
    </section>
  );
}
