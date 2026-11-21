import { renderHook } from "@testing-library/react";
import type { ReactNode } from "react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it } from "vitest";
import { I18nProvider } from "../i18n/I18nProvider";
import { summarize, usePageMeta, type PageMeta } from "./usePageMeta";

function wrapperAt(path: string) {
  return function Wrapper({ children }: { children: ReactNode }) {
    return (
      <MemoryRouter initialEntries={[path]}>
        <I18nProvider>{children}</I18nProvider>
      </MemoryRouter>
    );
  };
}

function meta(selector: string) {
  return document.head.querySelector<HTMLMetaElement>(selector)?.content;
}

beforeEach(() => {
  document.head.innerHTML = "";
  document.title = "";
});

describe("summarize", () => {
  it("collapses whitespace and keeps short text as is", () => {
    expect(summarize("  a   short\n text ")).toBe("a short text");
  });

  it("cuts long text at a word boundary and adds an ellipsis", () => {
    const text = "word ".repeat(60);

    const result = summarize(text, 50);

    expect(result.length).toBeLessThanOrEqual(50);
    expect(result.endsWith("…")).toBe(true);
    expect(result).not.toMatch(/wor…$/);
  });

  it("hard-cuts text without usable spaces", () => {
    expect(summarize("x".repeat(200), 20)).toBe(`${"x".repeat(19)}…`);
  });
});

describe("usePageMeta", () => {
  it("sets the title, description, canonical and Open Graph tags", () => {
    renderHook(() => usePageMeta({ title: "Courses", description: "Browse our courses." }), {
      wrapper: wrapperAt("/courses"),
    });

    expect(document.title).toBe("Courses | Learning Platform");
    expect(meta('meta[name="description"]')).toBe("Browse our courses.");
    expect(meta('meta[property="og:title"]')).toBe("Courses | Learning Platform");
    expect(meta('meta[property="og:type"]')).toBe("website");
    expect(meta('meta[property="og:locale"]')).toBe("en_US");
    expect(meta('meta[name="twitter:card"]')).toBe("summary");
    expect(document.head.querySelector<HTMLLinkElement>('link[rel="canonical"]')?.href).toBe(
      `${window.location.origin}/courses`,
    );
  });

  it("uses the brand alone as the title when no page title is given", () => {
    renderHook(() => usePageMeta({}), { wrapper: wrapperAt("/") });

    expect(document.title).toBe("Learning Platform");
    expect(document.head.querySelector('meta[name="description"]')).toBeNull();
  });

  it("marks pages as noindex and article-typed when asked", () => {
    renderHook(() => usePageMeta({ title: "Log in", noindex: true, type: "article" }), { wrapper: wrapperAt("/login") });

    expect(meta('meta[name="robots"]')).toBe("noindex, nofollow");
    expect(meta('meta[property="og:type"]')).toBe("article");
  });

  it("removes stale tags when the next render drops them", () => {
    const { rerender } = renderHook(({ m }: { m: PageMeta }) => usePageMeta(m), {
      wrapper: wrapperAt("/a"),
      initialProps: { m: { title: "A", description: "First", noindex: true } as PageMeta },
    });
    expect(meta('meta[name="robots"]')).toBe("noindex, nofollow");

    rerender({ m: { title: "B" } });

    expect(document.title).toBe("B | Learning Platform");
    expect(document.head.querySelector('meta[name="description"]')).toBeNull();
    expect(document.head.querySelector('meta[name="robots"]')).toBeNull();
  });

  it("leaves the tags untouched while the page is still loading", () => {
    document.title = "Previous";

    renderHook(() => usePageMeta(null), { wrapper: wrapperAt("/courses/x") });

    expect(document.title).toBe("Previous");
  });
});
