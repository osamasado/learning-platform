import type { Locale } from "../i18n/locales";
import { api } from "./client";
import type { ArticleDetail, ArticleSummary } from "./types";

export const articlesApi = {
  list: (locale: Locale) => api.get<ArticleSummary[]>(`/public/articles?locale=${locale}`),
  getBySlug: (slug: string, locale: Locale) =>
    api.get<ArticleDetail>(`/public/articles/${encodeURIComponent(slug)}?locale=${locale}`),
};
