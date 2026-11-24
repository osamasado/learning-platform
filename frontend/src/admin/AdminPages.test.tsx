import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { adminCourse, adminEnrollment, adminUser } from "../test/adminFixtures";
import { renderPage } from "../test/render";
import { currentUser } from "../test/studentFixtures";
import { AdminCalendarPage } from "./AdminCalendarPage";
import { AdminDashboardPage } from "./AdminDashboardPage";
import { AdminEnrollmentsPage } from "./AdminEnrollmentsPage";
import { AdminLayout } from "./AdminLayout";
import { AdminUsersPage } from "./AdminUsersPage";

vi.mock("../api/admin", () => ({
  adminApi: {
    listUsers: vi.fn(),
    listCourses: vi.fn(),
    createCourse: vi.fn(),
    updateCourse: vi.fn(),
    deleteCourse: vi.fn(),
    listArticles: vi.fn(),
    createArticle: vi.fn(),
    updateArticle: vi.fn(),
    deleteArticle: vi.fn(),
    listEnrollments: vi.fn(),
    listCalendarLessons: vi.fn(),
  },
}));

vi.mock("../auth/AuthContext", () => ({
  useAuth: () => ({ user: currentUser({ fullName: "Dev Admin", role: "admin" }), logout: vi.fn() }),
}));

beforeEach(() => {
  for (const fn of Object.values(adminApi)) vi.mocked(fn).mockReset();
});

describe("AdminLayout", () => {
  it("wraps the admin area in the portal shell with every section", () => {
    renderPage(<AdminLayout />, { url: "/admin" });

    expect(screen.getByText("Admin", { selector: ".portal-header__portal" })).toBeInTheDocument();
    const nav = screen.getByRole("navigation", { name: "Admin navigation" });
    for (const name of ["Dashboard", "Users", "Courses", "Articles", "Enrollments", "Trial requests", "Calendar", "Settings"]) {
      expect(within(nav).getByRole("link", { name })).toBeInTheDocument();
    }
    expect(within(nav).getByRole("link", { name: "Dashboard" })).toHaveAttribute("aria-current", "page");
  });
});

describe("AdminDashboardPage", () => {
  it("counts users, courses and enrollments and links to each list", async () => {
    vi.mocked(adminApi.listUsers).mockResolvedValue([adminUser(), adminUser({ id: "u2" })]);
    vi.mocked(adminApi.listCourses).mockResolvedValue([adminCourse()]);
    vi.mocked(adminApi.listEnrollments).mockResolvedValue([]);

    renderPage(<AdminDashboardPage />, { url: "/admin" });
    expect(screen.getByRole("status")).toHaveTextContent("Loading overview…");

    const users = await screen.findByRole("link", { name: "Users" });
    expect(users).toHaveAttribute("href", "/admin/users");
    expect(users.closest("div")).toHaveTextContent("2");
    expect(screen.getByRole("link", { name: "Courses" }).closest("div")).toHaveTextContent("1");
    expect(screen.getByRole("link", { name: "Enrollments" }).closest("div")).toHaveTextContent("0");
  });

  it("shows the error", async () => {
    vi.mocked(adminApi.listUsers).mockRejectedValue(new ApiError(403, "Admins only"));
    vi.mocked(adminApi.listCourses).mockResolvedValue([]);
    vi.mocked(adminApi.listEnrollments).mockResolvedValue([]);

    renderPage(<AdminDashboardPage />, { url: "/admin" });

    expect(await screen.findByRole("alert")).toHaveTextContent("Admins only");
  });
});

describe("AdminUsersPage", () => {
  it("lists users and filters by role through the API", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listUsers).mockResolvedValue([adminUser()]);
    renderPage(<AdminUsersPage />, { url: "/admin/users" });

    expect(await screen.findByText("teacher@example.test")).toBeInTheDocument();
    expect(screen.getByText("Dev Teacher")).toBeInTheDocument();
    expect(adminApi.listUsers).toHaveBeenCalledWith(undefined);

    await user.selectOptions(screen.getByLabelText("Filter by role"), "student");

    await waitFor(() => expect(adminApi.listUsers).toHaveBeenLastCalledWith("student"));
  });

  it("shows an empty message and an error", async () => {
    vi.mocked(adminApi.listUsers).mockResolvedValueOnce([]);
    const { unmount } = renderPage(<AdminUsersPage />, { url: "/admin/users" });
    expect(await screen.findByText("No users match this filter.")).toBeInTheDocument();
    unmount();

    vi.mocked(adminApi.listUsers).mockRejectedValueOnce(new ApiError(500, "Users unavailable"));
    renderPage(<AdminUsersPage />, { url: "/admin/users" });
    expect(await screen.findByRole("alert")).toHaveTextContent("Users unavailable");
  });
});

describe("AdminEnrollmentsPage", () => {
  it("lists enrollments and filters them by status in the browser", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listEnrollments).mockResolvedValue([
      adminEnrollment(),
      adminEnrollment({ id: "e2", studentFullName: "Kim Student", studentEmail: "kim@example.test", status: "cancelled", activatedAt: null }),
    ]);
    renderPage(<AdminEnrollmentsPage />, { url: "/admin/enrollments" });

    expect(await screen.findByText(/Sam Student/)).toBeInTheDocument();
    expect(screen.getByText(/Kim Student/)).toBeInTheDocument();
    expect(screen.getByText("—")).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText("Filter by status"), "cancelled");

    expect(screen.queryByText(/Sam Student/)).not.toBeInTheDocument();
    expect(screen.getByText(/Kim Student/)).toBeInTheDocument();
    expect(adminApi.listEnrollments).toHaveBeenCalledTimes(1);
  });

  it("explains when no enrollment matches and shows errors", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listEnrollments).mockResolvedValueOnce([adminEnrollment()]);
    const { unmount } = renderPage(<AdminEnrollmentsPage />, { url: "/admin/enrollments" });
    await screen.findByText(/Sam Student/);
    await user.selectOptions(screen.getByLabelText("Filter by status"), "pending_payment");
    expect(screen.getByText("No enrollments match this filter.")).toBeInTheDocument();
    unmount();

    vi.mocked(adminApi.listEnrollments).mockRejectedValueOnce(new ApiError(500, "Enrollments unavailable"));
    renderPage(<AdminEnrollmentsPage />, { url: "/admin/enrollments" });
    expect(await screen.findByRole("alert")).toHaveTextContent("Enrollments unavailable");
  });
});

describe("AdminCalendarPage", () => {
  it("offers a course filter and reloads the calendar for the chosen course", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listCourses).mockResolvedValue([adminCourse(), adminCourse({ id: "c2", slug: "business-english" })]);
    vi.mocked(adminApi.listCalendarLessons).mockResolvedValue([]);
    renderPage(<AdminCalendarPage />, { url: "/admin/calendar" });

    const filter = await screen.findByLabelText("Filter by course");
    await screen.findByRole("option", { name: "business-english" });
    expect(adminApi.listCalendarLessons).toHaveBeenCalledWith(expect.any(String), expect.any(String), undefined);

    await user.selectOptions(filter, "c2");

    await waitFor(() =>
      expect(adminApi.listCalendarLessons).toHaveBeenLastCalledWith(expect.any(String), expect.any(String), "c2"),
    );
  });
});
