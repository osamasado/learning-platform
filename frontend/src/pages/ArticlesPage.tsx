import { Link } from "react-router-dom";
import { articlesApi } from "../api/articles";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

export function ArticlesPage() {
  const { data: articles, error, loading } = useFetch(() => articlesApi.list(), []);

  if (loading) return <LoadingState label="Loading news…" />;
  if (error) return <ErrorState message={error} />;
  if (!articles || articles.length === 0) {
    return <EmptyState>No news posted yet. Check back soon.</EmptyState>;
  }

  return (
    <section>
      <h1>News</h1>
      <ul className="card-grid">
        {articles.map((article) => (
          <li key={article.slug} className="card">
            <h2>
              <Link to={`/articles/${article.slug}`}>{article.title}</Link>
            </h2>
            <p className="card-date">{article.publishedOn}</p>
            <p>{article.excerpt}</p>
          </li>
        ))}
      </ul>
    </section>
  );
}
