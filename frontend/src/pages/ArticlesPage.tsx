import { Link } from "react-router-dom";
import { articlesApi } from "../api/articles";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";

export function ArticlesPage() {
  const { locale, t, formatDate } = useI18n();
  usePageMeta({ title: t("articles.title"), description: t("meta.articles") });
  const { data: articles, error, loading } = useFetch(() => articlesApi.list(locale), [locale]);

  if (loading) return <LoadingState label={t("articles.loading")} />;
  if (error) return <ErrorState message={error} />;
  if (!articles || articles.length === 0) {
    return <EmptyState>{t("articles.empty")}</EmptyState>;
  }

  return (
    <section>
      <h1>{t("articles.title")}</h1>
      <ul className="card-grid">
        {articles.map((article) => (
          <li key={article.slug} className="card">
            <h2>
              <Link to={`/articles/${article.slug}`}>{article.title}</Link>
            </h2>
            <p className="card-date">{formatDate(article.publishedOn)}</p>
            <p>{article.excerpt}</p>
          </li>
        ))}
      </ul>
    </section>
  );
}
