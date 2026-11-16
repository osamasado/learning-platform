import { API_BASE_URL } from "../api/client";
import { studentApi } from "../api/student";
import type { LessonContent } from "../api/types";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";
import { safeHttpUrl } from "./safeUrl";

/** Uploaded files are private: ask for a short-lived signed URL, then hand it to the media element. */
function UploadedMedia({ content }: { content: LessonContent }) {
  const signed = useFetch(() => studentApi.signedMediaUrl(content.mediaAssetId ?? ""), [content.mediaAssetId]);

  if (signed.loading) return <LoadingState label={`Loading ${content.title}…`} />;
  if (signed.error || !signed.data) return <ErrorState message={signed.error ?? "This file is not available."} />;

  const src = `${API_BASE_URL}${signed.data.url}`;
  if (content.contentType === "video") {
    return <video controls src={src} className="lesson-media" aria-label={content.title} />;
  }
  if (content.contentType === "audio") {
    return <audio controls src={src} className="lesson-media" aria-label={content.title} />;
  }
  return (
    <a href={src} download>
      Download {content.title}
    </a>
  );
}

export function LessonContentItem({ content }: { content: LessonContent }) {
  let body;
  if (content.contentType === "text") {
    // Rendered as text, never as HTML.
    body = <p className="lesson-text">{content.bodyText}</p>;
  } else if (content.mediaAssetId) {
    body = <UploadedMedia content={content} />;
  } else {
    const href = safeHttpUrl(content.resourceUrl);
    body = href ? (
      <a href={href} target="_blank" rel="noopener noreferrer">
        Open {content.title}
      </a>
    ) : (
      <p className="empty-state">This link is not available.</p>
    );
  }

  return (
    <li className="lesson-content">
      <h3>{content.title}</h3>
      {body}
    </li>
  );
}
