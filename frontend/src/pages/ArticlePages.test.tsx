import { screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { articlesApi } from "../api/articles";
import { ApiError } from "../api/client";
import { article, articleDetail } from "../test/fixtures";
import { renderPage } from "../test/render";
import { ArticleDetailPage } from "./ArticleDetailPage";
import { ArticlesPage } from "./ArticlesPage";

vi.mock("../api/articles", () => ({ articlesApi: { list: vi.fn(), getBySlug: vi.fn() } }));

beforeEach(() => {
  vi.mocked(articlesApi.list).mockReset();
  vi.mocked(articlesApi.getBySlug).mockReset();
});

describe("ArticlesPage", () => {
  it("lists articles with a formatted date and a link", async () => {
    vi.mocked(articlesApi.list).mockResolvedValue([article()]);

    renderPage(<ArticlesPage />, { url: "/articles" });
    expect(screen.getByRole("status")).toBeInTheDocument();

    expect(await screen.findByRole("link", { name: "New term starts in January" })).toHaveAttribute(
      "href",
      "/articles/new-term",
    );
    expect(screen.getByText("November 12, 2026")).toBeInTheDocument();
    expect(screen.getByText("Enrolment is open.")).toBeInTheDocument();
  });

  it("formats dates in the active language", async () => {
    localStorage.setItem("locale", "de");
    vi.mocked(articlesApi.list).mockResolvedValue([article()]);

    renderPage(<ArticlesPage />, { url: "/articles" });

    expect(await screen.findByText("12. November 2026")).toBeInTheDocument();
  });

  it("shows an empty message and an error message", async () => {
    vi.mocked(articlesApi.list).mockResolvedValueOnce([]);
    const { unmount } = renderPage(<ArticlesPage />, { url: "/articles" });
    expect(await screen.findByText("No news posted yet. Check back soon.")).toBeInTheDocument();
    unmount();

    vi.mocked(articlesApi.list).mockRejectedValueOnce(new ApiError(500, "News are unavailable"));
    renderPage(<ArticlesPage />, { url: "/articles" });
    expect(await screen.findByRole("alert")).toHaveTextContent("News are unavailable");
  });
});

describe("ArticleDetailPage", () => {
  const options = { url: "/articles/new-term", path: "/articles/:slug" };

  it("shows the article and marks it as an article for sharing", async () => {
    vi.mocked(articlesApi.getBySlug).mockResolvedValue(articleDetail());

    renderPage(<ArticleDetailPage />, options);

    expect(await screen.findByRole("heading", { level: 1, name: "New term starts in January" })).toBeInTheDocument();
    expect(articlesApi.getBySlug).toHaveBeenCalledWith("new-term", "en");
    expect(screen.getByText("Full article text.")).toBeInTheDocument();
    expect(screen.getByText("November 12, 2026")).toBeInTheDocument();
    await waitFor(() =>
      expect(document.head.querySelector<HTMLMetaElement>('meta[property="og:type"]')?.content).toBe("article"),
    );
  });

  it("shows the error and keeps the page out of search indexes", async () => {
    vi.mocked(articlesApi.getBySlug).mockRejectedValue(new ApiError(404, "Article not found"));

    renderPage(<ArticleDetailPage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Article not found");
    await waitFor(() =>
      expect(document.head.querySelector<HTMLMetaElement>('meta[name="robots"]')?.content).toBe("noindex, nofollow"),
    );
  });
});
