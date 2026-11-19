import { useState, type FormEvent } from "react";
import { ApiError } from "../api/client";
import { adminApi } from "../api/admin";
import type { AdminCourse, AdminCourseTranslation } from "../api/types";
import { ErrorState } from "../components/RequestState";
import { CONTENT_LOCALES, STATUS_OPTIONS } from "./locales";

interface Props {
  /** The course being edited, or null to create a new one. */
  course: AdminCourse | null;
  onSaved: (message: string) => void;
  onCancel: () => void;
}

type TranslationDraft = Record<string, { title: string; description: string }>;

function draftFrom(course: AdminCourse | null): TranslationDraft {
  const draft: TranslationDraft = {};
  for (const { code } of CONTENT_LOCALES) {
    const existing = course?.translations.find((t) => t.locale === code);
    draft[code] = { title: existing?.title ?? "", description: existing?.description ?? "" };
  }
  return draft;
}

export function AdminCourseForm({ course, onSaved, onCancel }: Props) {
  const [slug, setSlug] = useState(course?.slug ?? "");
  const [status, setStatus] = useState(course?.status ?? "draft");
  const [level, setLevel] = useState(course?.level ?? "");
  const [language, setLanguage] = useState(course?.language ?? "");
  const [durationWeeks, setDurationWeeks] = useState(String(course?.durationWeeks ?? 4));
  const [highlights, setHighlights] = useState((course?.syllabusHighlights ?? []).join("\n"));
  const [translations, setTranslations] = useState<TranslationDraft>(draftFrom(course));
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  function setField(locale: string, field: "title" | "description", value: string) {
    setTranslations((prev) => ({ ...prev, [locale]: { ...prev[locale], [field]: value } }));
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    const filled: AdminCourseTranslation[] = [];
    for (const { code, label } of CONTENT_LOCALES) {
      const { title, description } = translations[code];
      if (!title.trim() && !description.trim()) continue;
      if (!title.trim() || !description.trim()) {
        setError(`${label}: fill in both the title and the description, or leave both empty.`);
        return;
      }
      filled.push({ locale: code, title: title.trim(), description: description.trim() });
    }
    if (filled.length === 0) {
      setError("Add at least one language.");
      return;
    }

    const body = {
      slug: slug.trim(),
      status,
      level: level.trim(),
      language: language.trim(),
      durationWeeks: Number(durationWeeks),
      syllabusHighlights: highlights
        .split("\n")
        .map((line) => line.trim())
        .filter(Boolean),
      translations: filled,
    };

    setSaving(true);
    try {
      if (course) {
        await adminApi.updateCourse(course.id, body);
        onSaved(`Saved “${body.slug}”.`);
      } else {
        await adminApi.createCourse(body);
        onSaved(`Created “${body.slug}”.`);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="admin-form" onSubmit={handleSubmit} aria-labelledby="course-form-title">
      <h2 id="course-form-title">{course ? `Edit ${course.slug}` : "New course"}</h2>

      <div className="form-field">
        <label htmlFor="course-slug">Slug</label>
        <input id="course-slug" value={slug} onChange={(e) => setSlug(e.target.value)} required
          pattern="[a-z0-9]+(-[a-z0-9]+)*" aria-describedby="course-slug-hint" />
        <p id="course-slug-hint" className="form-hint">Lowercase letters, digits and hyphens, for example german-a1.</p>
      </div>
      <div className="form-field">
        <label htmlFor="course-status">Status</label>
        <select id="course-status" value={status} onChange={(e) => setStatus(e.target.value)}>
          {STATUS_OPTIONS.map((o) => (
            <option key={o.value} value={o.value}>{o.label}</option>
          ))}
        </select>
      </div>
      <div className="form-field">
        <label htmlFor="course-level">Level</label>
        <input id="course-level" value={level} onChange={(e) => setLevel(e.target.value)} required />
      </div>
      <div className="form-field">
        <label htmlFor="course-language">Language taught</label>
        <input id="course-language" value={language} onChange={(e) => setLanguage(e.target.value)} required />
      </div>
      <div className="form-field">
        <label htmlFor="course-duration">Duration (weeks)</label>
        <input id="course-duration" type="number" min={1} value={durationWeeks}
          onChange={(e) => setDurationWeeks(e.target.value)} required />
      </div>
      <div className="form-field">
        <label htmlFor="course-highlights">Syllabus highlights</label>
        <textarea id="course-highlights" value={highlights} onChange={(e) => setHighlights(e.target.value)}
          aria-describedby="course-highlights-hint" />
        <p id="course-highlights-hint" className="form-hint">One highlight per line.</p>
      </div>

      {CONTENT_LOCALES.map(({ code, label, dir }) => (
        <fieldset key={code}>
          <legend>{label}</legend>
          <div className="form-field">
            <label htmlFor={`course-title-${code}`}>Title ({code})</label>
            <input id={`course-title-${code}`} dir={dir} value={translations[code].title}
              onChange={(e) => setField(code, "title", e.target.value)} />
          </div>
          <div className="form-field">
            <label htmlFor={`course-description-${code}`}>Description ({code})</label>
            <textarea id={`course-description-${code}`} dir={dir} value={translations[code].description}
              onChange={(e) => setField(code, "description", e.target.value)} />
          </div>
        </fieldset>
      ))}

      {error && <ErrorState message={error} />}
      <div className="form-actions">
        <button type="submit" className="button button--primary" disabled={saving}>
          {saving ? "Saving…" : "Save course"}
        </button>
        <button type="button" className="button button--secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </button>
      </div>
    </form>
  );
}
