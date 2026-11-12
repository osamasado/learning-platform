import { api } from "./client";
import type { AdminCourse, AdminEnrollment, AdminUser, CalendarLesson } from "./types";

export const adminApi = {
  listUsers: (role?: string) => api.get<AdminUser[]>(`/admin/users${role ? `?role=${role}` : ""}`),
  listCourses: () => api.get<AdminCourse[]>("/admin/courses"),
  listEnrollments: () => api.get<AdminEnrollment[]>("/admin/enrollments"),
  listCalendarLessons: (from: string, to: string, courseId?: string) =>
    api.get<CalendarLesson[]>(
      `/admin/lessons/calendar?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}${
        courseId ? `&courseId=${courseId}` : ""
      }`,
    ),
};
