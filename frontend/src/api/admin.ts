import { api } from "./client";
import type {
  AdminArticle,
  AdminCourse,
  AdminEnrollment,
  AdminTrialBooking,
  AdminUser,
  CalendarLesson,
  SaveArticleRequest,
  SaveCourseRequest,
} from "./types";

export const adminApi = {
  listUsers: (role?: string) => api.get<AdminUser[]>(`/admin/users${role ? `?role=${role}` : ""}`),
  listCourses: () => api.get<AdminCourse[]>("/admin/courses"),
  createCourse: (body: SaveCourseRequest) => api.post<AdminCourse>("/admin/courses", body),
  updateCourse: (id: string, body: SaveCourseRequest) => api.patch<AdminCourse>(`/admin/courses/${id}`, body),
  deleteCourse: (id: string) => api.delete<void>(`/admin/courses/${id}`),
  listArticles: () => api.get<AdminArticle[]>("/admin/articles"),
  createArticle: (body: SaveArticleRequest) => api.post<AdminArticle>("/admin/articles", body),
  updateArticle: (id: string, body: SaveArticleRequest) => api.patch<AdminArticle>(`/admin/articles/${id}`, body),
  deleteArticle: (id: string) => api.delete<void>(`/admin/articles/${id}`),
  listEnrollments: () => api.get<AdminEnrollment[]>("/admin/enrollments"),
  listTrialBookings: () => api.get<AdminTrialBooking[]>("/admin/trial-bookings"),
  updateTrialBookingStatus: (id: string, status: string) =>
    api.patch<AdminTrialBooking>(`/admin/trial-bookings/${id}`, { status }),
  listCalendarLessons: (from: string, to: string, courseId?: string) =>
    api.get<CalendarLesson[]>(
      `/admin/lessons/calendar?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}${
        courseId ? `&courseId=${courseId}` : ""
      }`,
    ),
};
