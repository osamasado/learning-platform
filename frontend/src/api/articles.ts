import { api } from "./client";
import type { ArticleDetail, ArticleSummary } from "./types";

export const articlesApi = {
  list: () => api.get<ArticleSummary[]>("/public/articles"),
  getBySlug: (slug: string) => api.get<ArticleDetail>(`/public/articles/${slug}`),
};
