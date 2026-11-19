import { useEffect } from "react";
import { useLocation } from "react-router-dom";
import { useI18n } from "../i18n/useI18n";

export interface PageMeta {
  /** Page-specific title; the brand name is appended. Omit for the home page (brand only). */
  title?: string;
  description?: string;
  /** Open Graph type: "website" (default) or "article". */
  type?: "website" | "article";
  /** Keep the page out of search indexes (login, etc.). */
  noindex?: boolean;
}

const OG_LOCALES = { en: "en_US", ar: "ar_AR", de: "de_DE" } as const;

function setMeta(attr: "name" | "property", key: string, content: string | undefined): void {
  const selector = `meta[${attr}="${key}"]`;
  let el = document.head.querySelector<HTMLMetaElement>(selector);
  if (content === undefined || content === "") {
    el?.remove();
    return;
  }
  if (!el) {
    el = document.createElement("meta");
    el.setAttribute(attr, key);
    document.head.appendChild(el);
  }
  el.content = content;
}

function setCanonical(href: string): void {
  let el = document.head.querySelector<HTMLLinkElement>('link[rel="canonical"]');
  if (!el) {
    el = document.createElement("link");
    el.rel = "canonical";
    document.head.appendChild(el);
  }
  el.href = href;
}

/** Trim to a length search engines show without cutting mid-word. */
export function summarize(text: string, max = 160): string {
  const flat = text.replace(/\s+/g, " ").trim();
  if (flat.length <= max) return flat;
  const cut = flat.slice(0, max - 1);
  const lastSpace = cut.lastIndexOf(" ");
  return `${(lastSpace > max * 0.6 ? cut.slice(0, lastSpace) : cut).trimEnd()}…`;
}

/**
 * Applies the document title, description, canonical URL, robots and Open Graph tags for the
 * current public page, in the active locale. Tags are rewritten per page, so none go stale.
 * Pass `null` while the page content is still loading to leave the tags untouched.
 */
export function usePageMeta(meta: PageMeta | null): void {
  const { locale, t } = useI18n();
  const { pathname } = useLocation();
  const brand = t("brand");

  const title = meta ? (meta.title ? `${meta.title} | ${brand}` : brand) : null;
  const description = meta?.description ? summarize(meta.description) : undefined;
  const type = meta?.type ?? "website";
  const noindex = meta?.noindex ?? false;

  useEffect(() => {
    if (title === null) return;
    const url = `${window.location.origin}${pathname}`;
    document.title = title;
    setMeta("name", "description", description);
    setMeta("name", "robots", noindex ? "noindex, nofollow" : undefined);
    setCanonical(url);
    setMeta("property", "og:site_name", brand);
    setMeta("property", "og:title", title);
    setMeta("property", "og:description", description);
    setMeta("property", "og:type", type);
    setMeta("property", "og:url", url);
    setMeta("property", "og:locale", OG_LOCALES[locale]);
    setMeta("name", "twitter:card", "summary");
  }, [title, description, type, noindex, pathname, locale, brand]);
}
