import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { PortalShell } from "./PortalShell";

const logout = vi.fn();

vi.mock("../auth/AuthContext", () => ({
  useAuth: () => ({
    user: { id: "1", email: "dev@example.test", fullName: "Dev Teacher", role: "teacher", locale: "ar" },
    logout,
  }),
}));

const items = [
  { to: "/teacher", label: "Dashboard", end: true },
  { to: "/teacher/calendar", label: "Calendar" },
];

function renderShell(path = "/teacher") {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          element={<PortalShell homePath="/teacher" portalName="Teacher" navLabel="Teacher navigation" items={items} />}
        >
          <Route path="teacher" element={<p>Dashboard content</p>} />
          <Route path="teacher/calendar" element={<p>Calendar content</p>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  logout.mockReset();
});

describe("PortalShell", () => {
  it("shows the portal, the signed-in user and the page content", () => {
    renderShell();

    expect(screen.getByText("Teacher", { selector: ".portal-header__portal" })).toBeInTheDocument();
    expect(screen.getByText("Dev Teacher")).toHaveAttribute("title", "dev@example.test");
    expect(screen.getByRole("main")).toHaveTextContent("Dashboard content");
  });

  it("offers a skip link to the main content", () => {
    renderShell();

    expect(screen.getByRole("link", { name: "Skip to main content" })).toHaveAttribute("href", "#main-content");
    expect(screen.getByRole("main")).toHaveAttribute("id", "main-content");
  });

  it("marks the current page in the navigation", () => {
    renderShell("/teacher/calendar");

    const nav = screen.getByRole("navigation", { name: "Teacher navigation" });
    expect(nav).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Calendar" })).toHaveAttribute("aria-current", "page");
    expect(screen.getByRole("link", { name: "Dashboard" })).not.toHaveAttribute("aria-current");
  });

  it("uses the signed-in user's language and direction", () => {
    renderShell();

    expect(document.documentElement).toHaveAttribute("lang", "ar");
    expect(document.documentElement).toHaveAttribute("dir", "rtl");
  });

  it("logs out", async () => {
    const user = userEvent.setup();
    renderShell();

    await user.click(screen.getByRole("button", { name: "Log out" }));

    expect(logout).toHaveBeenCalledTimes(1);
  });

  it("toggles the theme", async () => {
    const user = userEvent.setup();
    renderShell();

    await user.click(screen.getByRole("button", { name: "Switch to dark theme" }));

    expect(document.documentElement).toHaveAttribute("data-theme", "dark");
    expect(screen.getByRole("button", { name: "Switch to light theme" })).toBeInTheDocument();
  });
});
