import { useState, type FormEvent } from "react";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { useFetch } from "../api/useFetch";
import type { NotificationTemplate } from "../api/types";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";
import { CONTENT_LOCALES } from "./locales";

/** Fills {{placeholders}} with the sample values, the way the real email will look. */
function preview(text: string, template: NotificationTemplate): string {
  const samples = new Map(template.placeholders.map((placeholder) => [placeholder.name, placeholder.sample]));
  return text.replace(/\{\{(\w+)\}\}/g, (_match, name: string) => samples.get(name) ?? "");
}

interface EditorProps {
  template: NotificationTemplate;
  onChanged: (template: NotificationTemplate, message: string) => void;
}

function TemplateEditor({ template, onChanged }: EditorProps) {
  const [subject, setSubject] = useState(template.subject);
  const [body, setBody] = useState(template.body);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const dir = CONTENT_LOCALES.find((locale) => locale.code === template.locale)?.dir ?? "ltr";
  const draft = { ...template, subject, body };

  async function handleSave(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setBusy(true);
    try {
      const saved = await adminApi.saveNotificationTemplate(template.type, template.locale, { subject, body });
      onChanged(saved, `Saved the ${template.locale} text of “${template.label}”.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  async function handleReset() {
    setError(null);
    setBusy(true);
    try {
      const reset = await adminApi.resetNotificationTemplate(template.type, template.locale);
      onChanged(reset, `Reset the ${template.locale} text of “${template.label}” to the default.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="admin-form" onSubmit={handleSave} aria-label="Edit email text">
      <p className="form-hint">
        {template.custom
          ? "This language uses your own text."
          : template.locale === "en"
            ? "This is the built-in text."
            : "No text for this language yet: the English text is used."}{" "}
        Sent to: {template.audience}.
      </p>
      <div className="form-field">
        <label htmlFor="template-subject">Subject</label>
        <input id="template-subject" dir={dir} value={subject} maxLength={200}
          onChange={(e) => setSubject(e.target.value)} required />
      </div>
      <div className="form-field">
        <label htmlFor="template-body">Message</label>
        <textarea id="template-body" dir={dir} rows={8} value={body} maxLength={10000}
          onChange={(e) => setBody(e.target.value)} required />
      </div>

      <h3>Placeholders</h3>
      <p className="form-hint">Write them with double braces, for example {"{{fullName}}"}. Other names are rejected.</p>
      <ul className="settings-list">
        {template.placeholders.map((placeholder) => (
          <li key={placeholder.name}>
            <code>{`{{${placeholder.name}}}`}</code>: {placeholder.description}
          </li>
        ))}
      </ul>

      <section aria-label="Preview" className="settings-preview">
        <h3>Preview with sample values</h3>
        <p><strong>{preview(subject, draft)}</strong></p>
        <pre dir={dir}>{preview(body, draft)}</pre>
      </section>

      {error && <ErrorState message={error} />}
      <div className="form-actions">
        <button type="submit" className="button button--primary" disabled={busy}>
          {busy ? "Saving…" : "Save text"}
        </button>
        <button type="button" className="button button--secondary" onClick={() => void handleReset()}
          disabled={busy || !template.custom}>
          Reset to default
        </button>
      </div>
    </form>
  );
}

export function NotificationTemplatesEditor() {
  const { data, error, loading } = useFetch(() => adminApi.listNotificationTemplates(), []);
  const [changes, setChanges] = useState<Record<string, NotificationTemplate>>({});
  const [type, setType] = useState("");
  const [locale, setLocale] = useState("en");
  const [notice, setNotice] = useState<string | null>(null);

  if (loading) return <LoadingState label="Loading email texts…" />;
  if (error) return <ErrorState message={error} />;
  if (!data || data.length === 0) return <EmptyState>There are no notification types.</EmptyState>;

  const key = (template: NotificationTemplate) => `${template.type}:${template.locale}`;
  const merged = data.map((template) => changes[key(template)] ?? template);
  const types = [...new Map(merged.map((template) => [template.type, template.label])).entries()];
  const activeType = type || types[0][0];
  const current = merged.find((template) => template.type === activeType && template.locale === locale);

  return (
    <div>
      <h2>Email texts</h2>
      <div className="settings-pickers">
        <div className="form-field filter-field">
          <label htmlFor="template-type">Notification</label>
          <select id="template-type" value={activeType} onChange={(e) => { setType(e.target.value); setNotice(null); }}>
            {types.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </div>
        <div className="form-field filter-field">
          <label htmlFor="template-locale">Language</label>
          <select id="template-locale" value={locale} onChange={(e) => { setLocale(e.target.value); setNotice(null); }}>
            {CONTENT_LOCALES.map((option) => <option key={option.code} value={option.code}>{option.label}</option>)}
          </select>
        </div>
      </div>
      {notice && <p role="status" className="success-state">{notice}</p>}
      {current && (
        <TemplateEditor key={`${key(current)}:${current.custom}`} template={current}
          onChanged={(updated, message) => {
            setChanges((prev) => ({ ...prev, [key(updated)]: updated }));
            setNotice(message);
          }} />
      )}
    </div>
  );
}
