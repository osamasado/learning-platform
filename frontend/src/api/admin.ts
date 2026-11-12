import { api } from "./client";
import type { AdminCourse, AdminEnrollment, AdminUser } from "./types";

export const adminApi = {
  listUsers: (role?: string) => api.get<AdminUser[]>(`/admin/users${role ? `?role=${role}` : ""}`),
  listCourses: () => api.get<AdminCourse[]>("/admin/courses"),
  listEnrollments: () => api.get<AdminEnrollment[]>("/admin/enrollments"),
};
