import { act, renderHook } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { useTheme } from "./useTheme";

function mockSystemDark(matches: boolean) {
  vi.stubGlobal("matchMedia", (query: string) => ({ matches, media: query }));
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("useTheme", () => {
  it("follows the system theme until the user chooses one", () => {
    mockSystemDark(true);
    const { result } = renderHook(() => useTheme());

    expect(result.current.theme).toBe("system");
    expect(result.current.isDark).toBe(true);
    expect(document.documentElement).not.toHaveAttribute("data-theme");
  });

  it("is light when the system has no dark preference", () => {
    mockSystemDark(false);
    const { result } = renderHook(() => useTheme());

    expect(result.current.isDark).toBe(false);
  });

  it("toggles between dark and light, and remembers the choice", () => {
    mockSystemDark(false);
    const { result } = renderHook(() => useTheme());

    act(() => result.current.toggle());
    expect(result.current.theme).toBe("dark");
    expect(document.documentElement).toHaveAttribute("data-theme", "dark");
    expect(localStorage.getItem("theme")).toBe("dark");

    act(() => result.current.toggle());
    expect(result.current.theme).toBe("light");
    expect(document.documentElement).toHaveAttribute("data-theme", "light");
    expect(localStorage.getItem("theme")).toBe("light");
  });

  it("starts from a stored choice", () => {
    localStorage.setItem("theme", "dark");
    const { result } = renderHook(() => useTheme());

    expect(result.current.theme).toBe("dark");
    expect(result.current.isDark).toBe(true);
  });

  it("ignores an unknown stored value", () => {
    localStorage.setItem("theme", "sepia");
    const { result } = renderHook(() => useTheme());

    expect(result.current.theme).toBe("system");
  });

  it("still works when storage is unavailable", () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    mockSystemDark(false);
    const { result } = renderHook(() => useTheme());

    expect(() => act(() => result.current.toggle())).not.toThrow();
    expect(result.current.theme).toBe("dark");
  });
});
