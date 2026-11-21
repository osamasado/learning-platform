import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { authApi } from "../api/auth";
import { ApiError } from "../api/client";
import { meApi } from "../api/me";
import type { CurrentUser } from "../api/types";
import { AuthProvider, useAuth } from "./AuthContext";

vi.mock("../api/auth", () => ({
  authApi: { bootstrapCsrf: vi.fn(), login: vi.fn(), logout: vi.fn() },
}));
vi.mock("../api/me", () => ({ meApi: { get: vi.fn() } }));

const user: CurrentUser = { id: "1", email: "dev@example.test", fullName: "Dev Student", role: "student", locale: "en" };

function Probe() {
  const auth = useAuth();
  return (
    <div>
      <p>{auth.loading ? "loading" : "ready"}</p>
      <p>{auth.user ? auth.user.email : "anonymous"}</p>
      <button type="button" onClick={() => void auth.login("dev@example.test", "secret")}>
        login
      </button>
      <button type="button" onClick={() => void auth.logout()}>
        logout
      </button>
    </div>
  );
}

function renderProbe() {
  return render(
    <AuthProvider>
      <Probe />
    </AuthProvider>,
  );
}

beforeEach(() => {
  vi.mocked(authApi.bootstrapCsrf).mockReset().mockResolvedValue(undefined);
  vi.mocked(authApi.login).mockReset().mockResolvedValue(undefined);
  vi.mocked(authApi.logout).mockReset().mockResolvedValue(undefined);
  vi.mocked(meApi.get).mockReset();
});

describe("AuthProvider", () => {
  it("loads the signed-in user after fetching the CSRF cookie", async () => {
    vi.mocked(meApi.get).mockResolvedValue(user);
    renderProbe();

    expect(screen.getByText("loading")).toBeInTheDocument();
    expect(await screen.findByText("dev@example.test")).toBeInTheDocument();
    expect(screen.getByText("ready")).toBeInTheDocument();
    expect(authApi.bootstrapCsrf).toHaveBeenCalledTimes(1);
  });

  it("treats a 401 as signed out", async () => {
    vi.mocked(meApi.get).mockRejectedValue(new ApiError(401, "Unauthorized"));
    renderProbe();

    expect(await screen.findByText("ready")).toBeInTheDocument();
    expect(screen.getByText("anonymous")).toBeInTheDocument();
  });

  // Vitest fails the whole run on an unhandled rejection, so this also guards the `.catch` on the
  // bootstrap chain (SonarQube: floating promise).
  it("stays signed out when the session check fails", async () => {
    vi.mocked(authApi.bootstrapCsrf).mockRejectedValue(new Error("API unreachable"));
    renderProbe();

    expect(await screen.findByText("ready")).toBeInTheDocument();
    expect(screen.getByText("anonymous")).toBeInTheDocument();
  });

  it("signs in and then loads the user", async () => {
    const userEv = userEvent.setup();
    vi.mocked(meApi.get).mockRejectedValueOnce(new ApiError(401, "Unauthorized")).mockResolvedValue(user);
    renderProbe();
    await screen.findByText("anonymous");

    await userEv.click(screen.getByRole("button", { name: "login" }));

    expect(authApi.login).toHaveBeenCalledWith("dev@example.test", "secret");
    expect(await screen.findByText("dev@example.test")).toBeInTheDocument();
  });

  it("signs out and clears the user", async () => {
    const userEv = userEvent.setup();
    vi.mocked(meApi.get).mockResolvedValue(user);
    renderProbe();
    await screen.findByText("dev@example.test");

    await userEv.click(screen.getByRole("button", { name: "logout" }));

    await waitFor(() => expect(screen.getByText("anonymous")).toBeInTheDocument());
    expect(authApi.logout).toHaveBeenCalledTimes(1);
  });

  it("refuses to be used outside the provider", () => {
    const spy = vi.spyOn(console, "error").mockImplementation(() => undefined);

    expect(() => render(<Probe />)).toThrow("useAuth must be used within an AuthProvider");

    spy.mockRestore();
  });
});
