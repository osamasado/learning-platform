import { CalendarClock, GraduationCap, TrendingUp, Users, type LucideIcon } from "lucide-react";
import { Link } from "react-router-dom";
import { coursesApi } from "../api/courses";
import { useFetch } from "../api/useFetch";
import type { MessageKey } from "../i18n/messages";
import { LOCALES } from "../i18n/locales";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";
import { levelLabel } from "./levelLabel";

const FEATURED_COURSE_COUNT = 3;

const benefits: { icon: LucideIcon; titleKey: MessageKey; textKey: MessageKey }[] = [
  { icon: GraduationCap, titleKey: "home.benefit1Title", textKey: "home.benefit1Text" },
  { icon: CalendarClock, titleKey: "home.benefit2Title", textKey: "home.benefit2Text" },
  { icon: Users, titleKey: "home.benefit3Title", textKey: "home.benefit3Text" },
  { icon: TrendingUp, titleKey: "home.benefit4Title", textKey: "home.benefit4Text" },
];

export function HomePage() {
  const { locale, t, plural } = useI18n();
  usePageMeta({ description: t("home.intro") });
  const { data: courses } = useFetch(() => coursesApi.list(locale), [locale]);
  const featured = courses?.slice(0, FEATURED_COURSE_COUNT) ?? [];

  return (
    <>
      <section className="hero">
        <div className="hero__copy">
          <h1>{t("home.title")}</h1>
          <p>{t("home.intro")}</p>
          <div className="hero-actions">
            <Link to="/courses" className="button button--primary">
              {t("home.ctaCourses")}
            </Link>
            <Link to="/trial" className="button button--secondary">
              {t("home.ctaTrial")}
            </Link>
          </div>
        </div>
        <ul className="hero__languages" aria-hidden="true">
          {LOCALES.map((option) => (
            <li key={option.code} lang={option.code}>
              {option.label}
            </li>
          ))}
        </ul>
      </section>

      {featured.length > 0 && (
        <section className="home-section" aria-labelledby="home-courses">
          <div className="home-section__header">
            <h2 id="home-courses">{t("home.coursesTitle")}</h2>
            <Link to="/courses">{t("home.coursesAll")}</Link>
          </div>
          <ul className="card-grid">
            {featured.map((course) => (
              <li key={course.slug} className="card course-card">
                <span className="badge">{levelLabel(course.level, t)}</span>
                <h3>{course.title}</h3>
                <p>{course.description}</p>
                <p className="course-card__meta">{plural("weeks", course.durationWeeks)}</p>
                <Link to={`/courses/${course.slug}`} className="button button--secondary">
                  {t("courses.view")}
                  <span className="visually-hidden"> – {course.title}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="home-section" aria-labelledby="home-benefits">
        <h2 id="home-benefits">{t("home.benefitsTitle")}</h2>
        <ul className="benefit-grid">
          {benefits.map(({ icon: Icon, titleKey, textKey }) => (
            <li key={titleKey} className="benefit">
              <span className="benefit__icon">
                <Icon aria-hidden="true" size={24} />
              </span>
              <h3>{t(titleKey)}</h3>
              <p>{t(textKey)}</p>
            </li>
          ))}
        </ul>
      </section>

      <section className="cta-band" aria-labelledby="home-band">
        <div>
          <h2 id="home-band">{t("home.bandTitle")}</h2>
          <p>{t("home.bandText")}</p>
        </div>
        <Link to="/trial" className="button cta-band__button">
          {t("home.ctaTrial")}
        </Link>
      </section>
    </>
  );
}
