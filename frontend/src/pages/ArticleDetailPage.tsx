import { useParams } from "react-router-dom";
import { articlesApi } from "../api/articles";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";

export function ArticleDetailPage() {
  const { slug = "" } = useParams<{ slug: string }>();
  const { locale, t, formatDate } = useI18n();
  const { data: article, error, loading } = useFetch(() => articlesApi.getBySlug(slug, locale), [slug, locale]);

  usePageMeta(article ? { title: article.title, description: article.excerpt, type: "article" } : error ? { title: t("articles.title"), noindex: true } : null);

  if (loading) return <LoadingState label={t("articles.loadingOne")} />;
  if (error) return <ErrorState message={error} />;
  if (!article) return null;

  return (
    <article>
      <h1>{article.title}</h1>
      <p className="card-date">{formatDate(article.publishedOn)}</p>
      <p>{article.body}</p>
    </article>
  );
}
