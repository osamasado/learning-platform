import { useState, type FormEvent } from "react";
import { ApiError } from "../api/client";
import { adminApi } from "../api/admin";
import type { AdminArticle, AdminArticleTranslation } from "../api/types";
import { ErrorState } from "../components/RequestState";
import { CONTENT_LOCALES, STATUS_OPTIONS } from "./locales";

interface Props {
  /** The article being edited, or null to create a new one. */
  article: AdminArticle | null;
  onSaved: (message: string) => void;
  onCancel: () => void;
}

type TranslationDraft = Record<string, { title: string; excerpt: string; body: string }>;

function draftFrom(article: AdminArticle | null): TranslationDraft {
  const draft: TranslationDraft = {};
  for (const { code } of CONTENT_LOCALES) {
    const existing = article?.translations.find((t) => t.locale === code);
    draft[code] = { title: existing?.title ?? "", excerpt: existing?.excerpt ?? "", body: existing?.body ?? "" };
  }
  return draft;
}

export function AdminArticleForm({ article, onSaved, onCancel }: Props) {
  const [slug, setSlug] = useState(article?.slug ?? "");
  const [status, setStatus] = useState(article?.status ?? "draft");
  const [publishedOn, setPublishedOn] = useState(() => article?.publishedOn ?? new Date().toISOString().slice(0, 10));
  const [translations, setTranslations] = useState<TranslationDraft>(draftFrom(article));
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  function setField(locale: string, field: "title" | "excerpt" | "body", value: string) {
    setTranslations((prev) => ({ ...prev, [locale]: { ...prev[locale], [field]: value } }));
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const filled: AdminArticleTranslation[] = [];
    for (const { code, label } of CONTENT_LOCALES) {
      const { title, excerpt, body } = translations[code];
      if (!title.trim() && !excerpt.trim() && !body.trim()) continue;
      if (!title.trim() || !excerpt.trim() || !body.trim()) {
        setError(`${label}: fill in the title, excerpt and body, or leave all three empty.`);
        return;
      }
      filled.push({ locale: code, title: title.trim(), excerpt: excerpt.trim(), body: body.trim() });
    }
    if (filled.length === 0) {
      setError("Add at least one language.");
      return;
    }

    const request = { slug: slug.trim(), status, publishedOn, translations: filled };

    setSaving(true);
    try {
      if (article) {
        await adminApi.updateArticle(article.id, request);
        onSaved(`Saved “${request.slug}”.`);
      } else {
        await adminApi.createArticle(request);
        onSaved(`Created “${request.slug}”.`);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="admin-form" onSubmit={handleSubmit} aria-labelledby="article-form-title">
      <h2 id="article-form-title">{article ? `Edit ${article.slug}` : "New article"}</h2>

      <div className="form-field">
        <label htmlFor="article-slug">Slug</label>
        <input id="article-slug" value={slug} onChange={(e) => setSlug(e.target.value)} required
          pattern="[a-z0-9]+(-[a-z0-9]+)*" aria-describedby="article-slug-hint" />
        <p id="article-slug-hint" className="form-hint">Lowercase letters, digits and hyphens.</p>
      </div>
      <div className="form-field">
        <label htmlFor="article-status">Status</label>
        <select id="article-status" value={status} onChange={(e) => setStatus(e.target.value)}>
          {STATUS_OPTIONS.map((o) => (
            <option key={o.value} value={o.value}>{o.label}</option>
          ))}
        </select>
      </div>
      <div className="form-field">
        <label htmlFor="article-published-on">Publication date</label>
        <input id="article-published-on" type="date" value={publishedOn}
          onChange={(e) => setPublishedOn(e.target.value)} required />
      </div>

      {CONTENT_LOCALES.map(({ code, label, dir }) => (
        <fieldset key={code}>
          <legend>{label}</legend>
          <div className="form-field">
            <label htmlFor={`article-title-${code}`}>Title ({code})</label>
            <input id={`article-title-${code}`} dir={dir} maxLength={200} value={translations[code].title}
              onChange={(e) => setField(code, "title", e.target.value)} />
          </div>
          <div className="form-field">
            <label htmlFor={`article-excerpt-${code}`}>Excerpt ({code})</label>
            <textarea id={`article-excerpt-${code}`} dir={dir} maxLength={400} value={translations[code].excerpt}
              onChange={(e) => setField(code, "excerpt", e.target.value)} />
          </div>
          <div className="form-field">
            <label htmlFor={`article-body-${code}`}>Body ({code})</label>
            <textarea id={`article-body-${code}`} dir={dir} value={translations[code].body}
              onChange={(e) => setField(code, "body", e.target.value)} />
          </div>
        </fieldset>
      ))}

      {error && <ErrorState message={error} />}
      <div className="form-actions">
        <button type="submit" className="button button--primary" disabled={saving}>
          {saving ? "Saving…" : "Save article"}
        </button>
        <button type="button" className="button button--secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </button>
      </div>
    </form>
  );
}
