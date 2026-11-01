import { api } from "./client";
import type { CourseDetail, CourseSummary } from "./types";

export const coursesApi = {
  list: () => api.get<CourseSummary[]>("/public/courses"),
  getBySlug: (slug: string) => api.get<CourseDetail>(`/public/courses/${slug}`),
};
