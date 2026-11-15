import { api } from "./client";
import type { StudentCourseProgress, StudentCourseSummary } from "./types";

export const studentApi = {
  listCourses: () => api.get<StudentCourseSummary[]>("/student/courses"),
  getCourseProgress: (courseId: string) => api.get<StudentCourseProgress>(`/student/courses/${courseId}/progress`),
};
