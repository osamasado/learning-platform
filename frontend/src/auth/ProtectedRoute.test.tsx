import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { CurrentUser } from "../api/types";
import { ProtectedRoute } from "./ProtectedRoute";

const auth: { user: CurrentUser | null; loading: boolean } = { user: null, loading: false };

vi.mock("./AuthContext", () => ({ useAuth: () => auth }));

function renderAt(path: string, roles: string[]) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/" element={<p>Home</p>} />
        <Route path="/login" element={<p>Login page</p>} />
        <Route element={<ProtectedRoute allowedRoles={roles} />}>
          <Route path="/admin" element={<p>Admin area</p>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

const admin: CurrentUser = { id: "1", email: "a@b.test", fullName: "A", role: "admin", locale: "en" };

beforeEach(() => {
  auth.user = null;
  auth.loading = false;
});

describe("ProtectedRoute", () => {
  it("shows a status while the session is being checked", () => {
    auth.loading = true;

    renderAt("/admin", ["admin"]);

    expect(screen.getByRole("status")).toHaveTextContent("Checking your session…");
    expect(screen.queryByText("Admin area")).not.toBeInTheDocument();
  });

  it("sends anonymous visitors to the login page", () => {
    renderAt("/admin", ["admin"]);

    expect(screen.getByText("Login page")).toBeInTheDocument();
  });

  it("sends signed-in users without the right role home", () => {
    auth.user = { ...admin, role: "student" };

    renderAt("/admin", ["admin"]);

    expect(screen.getByText("Home")).toBeInTheDocument();
  });

  it("renders the area for an allowed role", () => {
    auth.user = admin;

    renderAt("/admin", ["admin", "teacher"]);

    expect(screen.getByText("Admin area")).toBeInTheDocument();
  });
});
