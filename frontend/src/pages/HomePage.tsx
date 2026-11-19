import { Link } from "react-router-dom";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";

export function HomePage() {
  const { t } = useI18n();
  usePageMeta({ description: t("home.intro") });

  return (
    <section className="hero">
      <h1>{t("home.title")}</h1>
      <p>{t("home.intro")}</p>
      <div className="hero-actions">
        <Link to="/trial" className="button button--primary">
          {t("home.ctaTrial")}
        </Link>
        <Link to="/courses" className="button button--secondary">
          {t("home.ctaCourses")}
        </Link>
      </div>
    </section>
  );
}
