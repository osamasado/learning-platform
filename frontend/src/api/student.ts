import { api } from "./client";
import type {
  AnswerInput,
  Attempt,
  LessonProgress,
  SignedUrl,
  StudentAssignment,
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

  getAssignment: (assignmentId: string) => api.get<StudentAssignment>(`/student/assignments/${assignmentId}`),
  listAttempts: (assignmentId: string) => api.get<Attempt[]>(`/student/assignments/${assignmentId}/attempts`),
  startAttempt: (assignmentId: string) => api.post<Attempt>(`/student/assignments/${assignmentId}/attempts`),
  saveAnswers: (attemptId: string, answers: AnswerInput[]) =>
    api.put<Attempt>(`/student/attempts/${attemptId}/answers`, { answers }),
  uploadAnswerFile: (attemptId: string, questionId: string, file: File) => {
    const form = new FormData();
    form.append("file", file);
    return api.postForm<Attempt>(`/student/attempts/${attemptId}/questions/${questionId}/file`, form);
  },
  removeAnswerFile: (attemptId: string, questionId: string) =>
    api.delete<Attempt>(`/student/attempts/${attemptId}/questions/${questionId}/file`),
  submitAttempt: (attemptId: string) => api.post<Attempt>(`/student/attempts/${attemptId}/submit`),
};
