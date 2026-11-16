import { api } from "./client";
import type {
  LessonProgress,
  SignedUrl,
  StudentAssignmentSummary,
  StudentCourseProgress,
  StudentCourseSummary,
  StudentLessonDetail,
} from "./types";

export const studentApi = {
  listCourses: () => api.get<StudentCourseSummary[]>("/student/courses"),
  getCourseProgress: (courseId: string) => api.get<StudentCourseProgress>(`/student/courses/${courseId}/progress`),
  getLesson: (lessonId: string) => api.get<StudentLessonDetail>(`/student/lessons/${lessonId}`),
  completeLesson: (lessonId: string) => api.post<LessonProgress>(`/student/lessons/${lessonId}/complete`),
  listLessonAssignments: (lessonId: string) =>
    api.get<StudentAssignmentSummary[]>(`/student/lessons/${lessonId}/assignments`),
  signedMediaUrl: (assetId: string) => api.post<SignedUrl>(`/media/${assetId}/signed-url`),
};
