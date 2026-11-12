import { api } from "./client";
import type { CalendarLesson, TeacherCourse } from "./types";

export const teacherApi = {
  listCourses: () => api.get<TeacherCourse[]>("/teacher/courses"),
  listCalendarLessons: (from: string, to: string) =>
    api.get<CalendarLesson[]>(`/teacher/lessons?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
};
