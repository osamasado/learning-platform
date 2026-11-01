import { useParams } from "react-router-dom";
import { articlesApi } from "../api/articles";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";

export function ArticleDetailPage() {
  const { slug = "" } = useParams<{ slug: string }>();
  const { data: article, error, loading } = useFetch(() => articlesApi.getBySlug(slug), [slug]);

  if (loading) return <LoadingState label="Loading article…" />;
  if (error) return <ErrorState message={error} />;
  if (!article) return null;

  return (
    <article>
      <h1>{article.title}</h1>
      <p className="card-date">{article.publishedOn}</p>
      <p>{article.body}</p>
    </article>
  );
}
