import { useMemo, useState } from "react";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import type { AdminArticle } from "../api/types";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { AdminArticleForm } from "./AdminArticleForm";

const statusOptions = [
  { value: "", label: "All statuses" },
  { value: "draft", label: "Draft" },
  { value: "published", label: "Published" },
];

function toRequest(article: AdminArticle, status: string) {
  return {
    slug: article.slug,
    status,
    publishedOn: article.publishedOn,
    translations: article.translations,
  };
}

function titleOf(article: AdminArticle): string {
  return (article.translations.find((t) => t.locale === "en") ?? article.translations[0])?.title ?? "";
}

export function AdminArticlesPage() {
  const [reloadKey, setReloadKey] = useState(0);
  const { data: articles, error, loading } = useFetch(() => adminApi.listArticles(), [reloadKey]);
  const [status, setStatus] = useState("");
  // undefined = form closed, null = creating, otherwise the article being edited.
  const [editing, setEditing] = useState<AdminArticle | null | undefined>(undefined);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const filtered = useMemo(
    () => (articles ?? []).filter((article) => !status || article.status === status),
    [articles, status],
  );

  function reload(message: string) {
    setNotice(message);
    setActionError(null);
    setEditing(undefined);
    setConfirmDeleteId(null);
    setReloadKey((key) => key + 1);
  }

  async function run(action: () => Promise<unknown>, message: string) {
    try {
      await action();
      reload(message);
    } catch (err) {
      setNotice(null);
      setActionError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  return (
    <section>
      <div className="page-toolbar">
        <h1>Articles</h1>
        <button type="button" className="button button--primary" onClick={() => { setEditing(null); setNotice(null); }}>
          New article
        </button>
      </div>

      {notice && <p role="status" className="success-state">{notice}</p>}
      {actionError && <ErrorState message={actionError} />}

      {editing !== undefined && (
        <AdminArticleForm
          key={editing?.id ?? "new"}
          article={editing}
          onSaved={reload}
          onCancel={() => setEditing(undefined)}
        />
      )}

      <div className="form-field filter-field">
        <label htmlFor="article-status-filter">Filter by status</label>
        <select id="article-status-filter" value={status} onChange={(event) => setStatus(event.target.value)}>
          {statusOptions.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      {loading && <LoadingState label="Loading articles…" />}
      {error && <ErrorState message={error} />}
      {!loading && !error && filtered.length === 0 && <EmptyState>No articles match this filter.</EmptyState>}

      {!loading && !error && filtered.length > 0 && (
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Title</th>
                <th scope="col">Slug</th>
                <th scope="col">Status</th>
                <th scope="col">Date</th>
                <th scope="col">Languages</th>
                <th scope="col">Actions</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((article) => (
                <tr key={article.id}>
                  <td>{titleOf(article)}</td>
                  <td>{article.slug}</td>
                  <td>{article.status}</td>
                  <td>{article.publishedOn}</td>
                  <td>{article.translations.map((t) => t.locale).join(", ")}</td>
                  <td>
                    <div className="row-actions">
                      <button type="button" className="button button--secondary button--small"
                        onClick={() => { setEditing(article); setNotice(null); }}
                        aria-label={`Edit ${article.slug}`}>Edit</button>
                      {article.status === "draft" ? (
                        <button type="button" className="button button--secondary button--small"
                          onClick={() => run(() => adminApi.updateArticle(article.id, toRequest(article, "published")),
                            `Published “${article.slug}”.`)}
                          aria-label={`Publish ${article.slug}`}>Publish</button>
                      ) : (
                        <button type="button" className="button button--secondary button--small"
                          onClick={() => run(() => adminApi.updateArticle(article.id, toRequest(article, "draft")),
                            `Moved “${article.slug}” back to draft.`)}
                          aria-label={`Unpublish ${article.slug}`}>Unpublish</button>
                      )}
                      {article.status === "draft" &&
                        (confirmDeleteId === article.id ? (
                          <>
                            <button type="button" className="button button--danger-solid button--small row-actions__danger"
                              onClick={() => run(() => adminApi.deleteArticle(article.id), `Deleted “${article.slug}”.`)}
                              aria-label={`Confirm delete ${article.slug}`}>Confirm delete</button>
                            <button type="button" className="button button--secondary button--small"
                              onClick={() => setConfirmDeleteId(null)}>Cancel</button>
                          </>
                        ) : (
                          <button type="button" className="button button--danger button--small row-actions__danger"
                            onClick={() => setConfirmDeleteId(article.id)}
                            aria-label={`Delete ${article.slug}`}>Delete</button>
                        ))}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
