/**
 * Teacher-authored links are untrusted: only http(s) may be rendered as a link, so a stored
 * "javascript:" or "data:" URL can never run in a student's browser. Returns null otherwise.
 */
export function safeHttpUrl(value: string | null | undefined): string | null {
  if (!value) return null;
  try {
    const url = new URL(value);
    return url.protocol === "https:" || url.protocol === "http:" ? url.href : null;
  } catch {
    return null;
  }
}
