import type { Locale } from "../i18n/locales";
import { api } from "./client";
import type { CourseDetail, CourseSummary } from "./types";

export const coursesApi = {
  list: (locale: Locale) => api.get<CourseSummary[]>(`/public/courses?locale=${locale}`),
  getBySlug: (slug: string, locale: Locale) =>
    api.get<CourseDetail>(`/public/courses/${encodeURIComponent(slug)}?locale=${locale}`),
};
