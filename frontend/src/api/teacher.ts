import { api } from "./client";
import type {
  CalendarLesson,
  GradeRequest,
  SignedUrl,
  Submission,
  TeacherAssignment,
  TeacherAttempt,
  TeacherCourse,
  TeacherCourseProgress,
  TeacherDashboard,
  TeacherLesson,
} from "./types";

export const teacherApi = {
  listCourses: () => api.get<TeacherCourse[]>("/teacher/courses"),
  listCalendarLessons: (from: string, to: string) =>
    api.get<CalendarLesson[]>(`/teacher/lessons?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),

  getDashboard: () => api.get<TeacherDashboard>("/teacher/dashboard"),
  getCourseProgress: (courseId: string) => api.get<TeacherCourseProgress>(`/teacher/courses/${courseId}/progress`),
  listLessons: (courseId: string) => api.get<TeacherLesson[]>(`/teacher/courses/${courseId}/lessons`),
  listLessonAssignments: (lessonId: string) =>
    api.get<TeacherAssignment[]>(`/teacher/lessons/${lessonId}/assignments`),

  listSubmissions: (assignmentId: string, status?: "submitted" | "graded") =>
    api.get<Submission[]>(
      `/teacher/assignments/${assignmentId}/submissions${status ? `?status=${status}` : ""}`,
    ),
  getAttempt: (attemptId: string) => api.get<TeacherAttempt>(`/teacher/attempts/${attemptId}`),
  gradeAttempt: (attemptId: string, request: GradeRequest) =>
    api.put<TeacherAttempt>(`/teacher/attempts/${attemptId}/grade`, request),
  signedMediaUrl: (assetId: string) => api.post<SignedUrl>(`/media/${assetId}/signed-url`),
};
