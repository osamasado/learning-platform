import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import type { CurrentUser } from "../api/types";
import { I18nProvider } from "../i18n/I18nProvider";
import { LoginPage } from "./LoginPage";

const auth: { user: CurrentUser | null; login: ReturnType<typeof vi.fn> } = { user: null, login: vi.fn() };

vi.mock("../auth/AuthContext", () => ({ useAuth: () => auth }));

function Landed() {
  const { pathname } = useLocation();
  return <p>Landed at {pathname}</p>;
}

function renderLogin(entry: string | { pathname: string; state?: unknown } = "/login") {
  return render(
    <MemoryRouter initialEntries={[entry]}>
      <I18nProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="*" element={<Landed />} />
        </Routes>
      </I18nProvider>
    </MemoryRouter>,
  );
}

function userWithRole(role: string): CurrentUser {
  return { id: "1", email: "dev@example.test", fullName: "Dev", role, locale: "en" };
}

beforeEach(() => {
  auth.user = null;
  auth.login = vi.fn().mockResolvedValue(undefined);
});

describe("LoginPage", () => {
  it("is kept out of search indexes", () => {
    renderLogin();

    expect(document.head.querySelector<HTMLMetaElement>('meta[name="robots"]')?.content).toBe("noindex, nofollow");
  });

  it("signs in with the entered credentials and goes home", async () => {
    const user = userEvent.setup();
    renderLogin();
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.type(screen.getByLabelText("Password"), "secret");

    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(auth.login).toHaveBeenCalledWith("dev@example.test", "secret");
    expect(await screen.findByText("Landed at /")).toBeInTheDocument();
  });

  it("returns to the page that required the login", async () => {
    const user = userEvent.setup();
    renderLogin({ pathname: "/login", state: { from: { pathname: "/student" } } });
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.type(screen.getByLabelText("Password"), "secret");

    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByText("Landed at /student")).toBeInTheDocument();
  });

  it("shows the server's message when the credentials are wrong", async () => {
    const user = userEvent.setup();
    auth.login.mockRejectedValue(new ApiError(401, "Invalid email or password"));
    renderLogin();
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.type(screen.getByLabelText("Password"), "wrong");

    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Invalid email or password");
    expect(screen.getByRole("button", { name: "Log in" })).toBeEnabled();
  });

  it("shows a generic message for unexpected failures", async () => {
    const user = userEvent.setup();
    auth.login.mockRejectedValue(new Error("offline"));
    renderLogin();
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.type(screen.getByLabelText("Password"), "secret");

    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });

  it.each([
    ["admin", "/admin"],
    ["teacher", "/teacher"],
    ["student", "/student"],
    ["guest", "/"],
  ])("redirects a signed-in %s to %s", (role, path) => {
    auth.user = userWithRole(role);

    renderLogin();

    expect(screen.getByText(`Landed at ${path}`)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Log in" })).not.toBeInTheDocument();
  });

  it("sends a signed-in user back to the page they came from", () => {
    auth.user = userWithRole("student");

    renderLogin({ pathname: "/login", state: { from: { pathname: "/student/courses/1" } } });

    expect(screen.getByText("Landed at /student/courses/1")).toBeInTheDocument();
  });
});
