import { beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi } from "./admin";
import { articlesApi } from "./articles";
import { authApi } from "./auth";
import { api } from "./client";
import { contactApi } from "./contact";
import { coursesApi } from "./courses";
import { meApi } from "./me";
import { studentApi } from "./student";
import { teacherApi } from "./teacher";
import { trialBookingsApi } from "./trialBookings";

vi.mock("./client", () => ({
  api: { get: vi.fn(), post: vi.fn(), postForm: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn() },
  ApiError: class ApiError extends Error {},
}));

beforeEach(() => {
  for (const fn of Object.values(api)) vi.mocked(fn).mockReset().mockResolvedValue(undefined);
});

type Verb = keyof typeof api;
type Case = [name: string, call: () => unknown, verb: Verb, path: string, body?: unknown];

const file = new File(["x"], "a.pdf");

const cases: Case[] = [
  ["auth.bootstrapCsrf", () => authApi.bootstrapCsrf(), "get", "/auth/csrf"],
  ["auth.login", () => authApi.login("a@b.test", "pw"), "post", "/auth/login", { email: "a@b.test", password: "pw" }],
  ["auth.logout", () => authApi.logout(), "post", "/auth/logout"],
  ["me.get", () => meApi.get(), "get", "/me"],
  ["courses.list", () => coursesApi.list("de"), "get", "/public/courses?locale=de"],
  ["courses.getBySlug", () => coursesApi.getBySlug("a b", "en"), "get", "/public/courses/a%20b?locale=en"],
  ["articles.list", () => articlesApi.list("ar"), "get", "/public/articles?locale=ar"],
  ["articles.getBySlug", () => articlesApi.getBySlug("x/y", "en"), "get", "/public/articles/x%2Fy?locale=en"],
  [
    "contact.submit",
    () => contactApi.submit({ fullName: "A", email: "a@b.test", message: "m" }),
    "post",
    "/public/contact",
    { fullName: "A", email: "a@b.test", message: "m" },
  ],
  [
    "trialBookings.submit",
    () => trialBookingsApi.submit({ fullName: "A", email: "a@b.test", interestedCourseSlug: "c" }),
    "post",
    "/public/trial-bookings",
    { fullName: "A", email: "a@b.test", interestedCourseSlug: "c" },
  ],

  ["admin.listUsers", () => adminApi.listUsers(), "get", "/admin/users"],
  ["admin.listUsers(role)", () => adminApi.listUsers("student"), "get", "/admin/users?role=student"],
  ["admin.listCourses", () => adminApi.listCourses(), "get", "/admin/courses"],
  ["admin.deleteCourse", () => adminApi.deleteCourse("c1"), "delete", "/admin/courses/c1"],
  ["admin.listArticles", () => adminApi.listArticles(), "get", "/admin/articles"],
  ["admin.deleteArticle", () => adminApi.deleteArticle("a1"), "delete", "/admin/articles/a1"],
  ["admin.listEnrollments", () => adminApi.listEnrollments(), "get", "/admin/enrollments"],
  ["admin.listTrialBookings", () => adminApi.listTrialBookings(), "get", "/admin/trial-bookings"],
  ["admin.getNotificationSettings", () => adminApi.getNotificationSettings(), "get", "/admin/settings/notifications"],
  ["admin.listNotificationTemplates", () => adminApi.listNotificationTemplates(), "get", "/admin/settings/notification-templates"],
  [
    "admin.sendTestEmail",
    () => adminApi.sendTestEmail("me@example.com"),
    "post",
    "/admin/settings/notifications/test-email",
    { to: "me@example.com" },
  ],
  [
    "admin.saveNotificationTemplate",
    () => adminApi.saveNotificationTemplate("trial_booking", "de", { subject: "S", body: "B" }),
    "put",
    "/admin/settings/notification-templates/trial_booking/de",
    { subject: "S", body: "B" },
  ],
  [
    "admin.resetNotificationTemplate",
    () => adminApi.resetNotificationTemplate("trial_booking", "de"),
    "delete",
    "/admin/settings/notification-templates/trial_booking/de",
  ],
  [
    "admin.listCalendarLessons",
    () => adminApi.listCalendarLessons("2026-11-01T00:00:00Z", "2026-12-01T00:00:00Z"),
    "get",
    "/admin/lessons/calendar?from=2026-11-01T00%3A00%3A00Z&to=2026-12-01T00%3A00%3A00Z",
  ],
  [
    "admin.listCalendarLessons(course)",
    () => adminApi.listCalendarLessons("f", "t", "c1"),
    "get",
    "/admin/lessons/calendar?from=f&to=t&courseId=c1",
  ],

  ["teacher.listCourses", () => teacherApi.listCourses(), "get", "/teacher/courses"],
  ["teacher.getDashboard", () => teacherApi.getDashboard(), "get", "/teacher/dashboard"],
  ["teacher.listCalendarLessons", () => teacherApi.listCalendarLessons("f+1", "t"), "get", "/teacher/lessons?from=f%2B1&to=t"],
  ["teacher.getCourseProgress", () => teacherApi.getCourseProgress("c1"), "get", "/teacher/courses/c1/progress"],
  ["teacher.listLessons", () => teacherApi.listLessons("c1"), "get", "/teacher/courses/c1/lessons"],
  ["teacher.listLessonAssignments", () => teacherApi.listLessonAssignments("l1"), "get", "/teacher/lessons/l1/assignments"],
  ["teacher.listSubmissions", () => teacherApi.listSubmissions("a1"), "get", "/teacher/assignments/a1/submissions"],
  [
    "teacher.listSubmissions(status)",
    () => teacherApi.listSubmissions("a1", "graded"),
    "get",
    "/teacher/assignments/a1/submissions?status=graded",
  ],
  ["teacher.getAttempt", () => teacherApi.getAttempt("t1"), "get", "/teacher/attempts/t1"],
  [
    "teacher.gradeAttempt",
    () => teacherApi.gradeAttempt("t1", { feedback: "ok" }),
    "put",
    "/teacher/attempts/t1/grade",
    { feedback: "ok" },
  ],
  ["teacher.signedMediaUrl", () => teacherApi.signedMediaUrl("m1"), "post", "/media/m1/signed-url"],

  ["student.listCourses", () => studentApi.listCourses(), "get", "/student/courses"],
  ["student.getCourseProgress", () => studentApi.getCourseProgress("c1"), "get", "/student/courses/c1/progress"],
  ["student.getLesson", () => studentApi.getLesson("l1"), "get", "/student/lessons/l1"],
  ["student.completeLesson", () => studentApi.completeLesson("l1"), "post", "/student/lessons/l1/complete"],
  ["student.listLessonAssignments", () => studentApi.listLessonAssignments("l1"), "get", "/student/lessons/l1/assignments"],
  ["student.signedMediaUrl", () => studentApi.signedMediaUrl("m1"), "post", "/media/m1/signed-url"],
  ["student.getAssignment", () => studentApi.getAssignment("a1"), "get", "/student/assignments/a1"],
  ["student.listAttempts", () => studentApi.listAttempts("a1"), "get", "/student/assignments/a1/attempts"],
  ["student.startAttempt", () => studentApi.startAttempt("a1"), "post", "/student/assignments/a1/attempts"],
  [
    "student.saveAnswers",
    () => studentApi.saveAnswers("t1", [{ questionId: "q1", textResponse: "x" }]),
    "put",
    "/student/attempts/t1/answers",
    { answers: [{ questionId: "q1", textResponse: "x" }] },
  ],
  ["student.removeAnswerFile", () => studentApi.removeAnswerFile("t1", "q1"), "delete", "/student/attempts/t1/questions/q1/file"],
  ["student.submitAttempt", () => studentApi.submitAttempt("t1"), "post", "/student/attempts/t1/submit"],
];

describe("API endpoints", () => {
  it.each(cases)("%s", (_name, call, verb, path, body) => {
    call();

    const fn = vi.mocked(api[verb]) as ReturnType<typeof vi.fn>;
    expect(fn).toHaveBeenCalledTimes(1);
    expect(fn.mock.calls[0][0]).toBe(path);
    if (body !== undefined) expect(fn.mock.calls[0][1]).toEqual(body);
  });

  it("sends course and article payloads as POST and PATCH bodies", () => {
    const course = { slug: "c" } as never;
    const article = { slug: "a" } as never;

    adminApi.createCourse(course);
    adminApi.updateCourse("c1", course);
    adminApi.createArticle(article);
    adminApi.updateArticle("a1", article);
    adminApi.updateTrialBookingStatus("t1", "contacted");

    expect(api.post).toHaveBeenCalledWith("/admin/courses", course);
    expect(api.patch).toHaveBeenCalledWith("/admin/courses/c1", course);
    expect(api.post).toHaveBeenCalledWith("/admin/articles", article);
    expect(api.patch).toHaveBeenCalledWith("/admin/articles/a1", article);
    expect(api.patch).toHaveBeenCalledWith("/admin/trial-bookings/t1", { status: "contacted" });
  });

  it("uploads answer files as multipart form data", () => {
    studentApi.uploadAnswerFile("t1", "q1", file);

    const [path, form] = vi.mocked(api.postForm).mock.calls[0] as [string, FormData];
    expect(path).toBe("/student/attempts/t1/questions/q1/file");
    expect(form.get("file")).toBeInstanceOf(File);
  });
});
