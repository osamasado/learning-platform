import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "./App";
import type { CurrentUser } from "./api/types";
import { I18nProvider } from "./i18n/I18nProvider";
import { currentUser, courseSummary } from "./test/studentFixtures";
import { teacherDashboard } from "./test/teacherFixtures";

const auth: { user: CurrentUser | null; loading: boolean } = { user: null, loading: false };

vi.mock("./auth/AuthContext", () => ({
  useAuth: () => ({ ...auth, login: vi.fn(), logout: vi.fn() }),
}));
vi.mock("./api/courses", () => ({ coursesApi: { list: vi.fn().mockResolvedValue([]), getBySlug: vi.fn() } }));
vi.mock("./api/articles", () => ({ articlesApi: { list: vi.fn().mockResolvedValue([]), getBySlug: vi.fn() } }));
vi.mock("./api/student", () => ({
  studentApi: { listCourses: vi.fn().mockResolvedValue([]) },
}));
vi.mock("./api/teacher", () => ({
  teacherApi: { getDashboard: vi.fn(), listCalendarLessons: vi.fn().mockResolvedValue([]) },
}));
vi.mock("./api/admin", () => ({
  adminApi: {
    listUsers: vi.fn().mockResolvedValue([]),
    listCourses: vi.fn().mockResolvedValue([]),
    listEnrollments: vi.fn().mockResolvedValue([]),
  },
}));

async function renderAt(path: string) {
  const { teacherApi } = await import("./api/teacher");
  vi.mocked(teacherApi.getDashboard).mockResolvedValue(teacherDashboard());
  return render(
    <MemoryRouter initialEntries={[path]}>
      <I18nProvider>
        <App />
      </I18nProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  auth.user = null;
  auth.loading = false;
});

describe("App routes", () => {
  it.each([
    ["/", "Learn a language with a real teacher, on your schedule"],
    ["/trial", "Book a free trial lesson"],
    ["/contact", "Contact us"],
    ["/login", "Log in"],
  ])("serves the public page %s", async (path, heading) => {
    await renderAt(path);

    expect(await screen.findByRole("heading", { level: 1, name: heading })).toBeInTheDocument();
    expect(screen.getByRole("banner")).toBeInTheDocument();
  });

  it("serves the course and news lists (empty here)", async () => {
    const courses = await renderAt("/courses");
    expect(await screen.findByText("No courses are published yet. Check back soon.")).toBeInTheDocument();
    courses.unmount();

    await renderAt("/articles");
    expect(await screen.findByText("No news posted yet. Check back soon.")).toBeInTheDocument();
  });

  it.each(["/admin", "/teacher", "/student"])("sends anonymous visitors from %s to the login page", async (path) => {
    await renderAt(path);

    expect(await screen.findByRole("heading", { level: 1, name: "Log in" })).toBeInTheDocument();
  });

  it("keeps a student out of the admin area", async () => {
    auth.user = currentUser();

    await renderAt("/admin");

    expect(await screen.findByRole("heading", { level: 1, name: /Learn a language/ })).toBeInTheDocument();
  });

  it("shows each role its own area", async () => {
    auth.user = currentUser({ role: "student" });
    const student = await renderAt("/student");
    expect(await screen.findByRole("heading", { level: 1, name: /Welcome back/ })).toBeInTheDocument();
    expect(screen.getByRole("navigation", { name: "Student navigation" })).toBeInTheDocument();
    student.unmount();

    auth.user = currentUser({ role: "teacher", fullName: "Dev Teacher" });
    const teacher = await renderAt("/teacher");
    expect(await screen.findByRole("heading", { level: 1, name: "Teacher dashboard" })).toBeInTheDocument();
    teacher.unmount();

    auth.user = currentUser({ role: "admin", fullName: "Dev Admin" });
    await renderAt("/admin/users");
    expect(await screen.findByRole("heading", { level: 1, name: "Users" })).toBeInTheDocument();
    expect(screen.getByRole("navigation", { name: "Admin navigation" })).toBeInTheDocument();
  });

  it("uses the course data the student API returns", async () => {
    auth.user = currentUser({ role: "student" });
    const { studentApi } = await import("./api/student");
    vi.mocked(studentApi.listCourses).mockResolvedValueOnce([courseSummary()]);

    await renderAt("/student");

    expect(await screen.findByRole("link", { name: "German A1" })).toBeInTheDocument();
  });
});
