import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { adminArticle } from "../test/adminFixtures";
import { renderPage } from "../test/render";
import { AdminArticleForm } from "./AdminArticleForm";
import { AdminArticlesPage } from "./AdminArticlesPage";

vi.mock("../api/admin", () => ({
  adminApi: {
    listArticles: vi.fn(),
    createArticle: vi.fn(),
    updateArticle: vi.fn(),
    deleteArticle: vi.fn(),
  },
}));

beforeEach(() => {
  for (const fn of Object.values(adminApi)) vi.mocked(fn).mockReset();
});

describe("AdminArticleForm", () => {
  function setup(article = null as ReturnType<typeof adminArticle> | null) {
    const onSaved = vi.fn();
    const onCancel = vi.fn();
    render(<AdminArticleForm article={article} onSaved={onSaved} onCancel={onCancel} />);
    return { onSaved, onCancel };
  }

  async function fillEnglish(user: ReturnType<typeof userEvent.setup>) {
    await user.type(screen.getByLabelText("Title (en)"), "Open day");
    await user.type(screen.getByLabelText("Excerpt (en)"), "Come along.");
    await user.type(screen.getByLabelText("Body (en)"), "All welcome.");
  }

  it("defaults the publication date to today and the status to draft", () => {
    setup();

    expect(screen.getByRole("heading", { name: "New article" })).toBeInTheDocument();
    expect(screen.getByLabelText("Publication date")).toHaveValue(new Date().toISOString().slice(0, 10));
    expect(screen.getByLabelText("Status")).toHaveValue("draft");
  });

  it("creates an article from the filled-in languages only", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.createArticle).mockResolvedValue(adminArticle());
    const { onSaved } = setup();
    await user.type(screen.getByLabelText("Slug"), "open-day");
    await fillEnglish(user);

    await user.click(screen.getByRole("button", { name: "Save article" }));

    await waitFor(() =>
      expect(adminApi.createArticle).toHaveBeenCalledWith({
        slug: "open-day",
        status: "draft",
        publishedOn: new Date().toISOString().slice(0, 10),
        translations: [{ locale: "en", title: "Open day", excerpt: "Come along.", body: "All welcome." }],
      }),
    );
    expect(onSaved).toHaveBeenCalledWith("Created “open-day”.");
  });

  it("edits an existing article, prefilled", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateArticle).mockResolvedValue(adminArticle());
    const { onSaved } = setup(adminArticle());
    expect(screen.getByRole("heading", { name: "Edit new-term" })).toBeInTheDocument();
    expect(screen.getByLabelText("Publication date")).toHaveValue("2026-11-12");
    expect(screen.getByLabelText("Body (en)")).toHaveValue("Details.");

    await user.click(screen.getByRole("button", { name: "Save article" }));

    await waitFor(() => expect(adminApi.updateArticle).toHaveBeenCalledWith("ar1", expect.objectContaining({ slug: "new-term" })));
    expect(onSaved).toHaveBeenCalledWith("Saved “new-term”.");
  });

  it("asks for at least one language", async () => {
    const user = userEvent.setup();
    setup();
    await user.type(screen.getByLabelText("Slug"), "open-day");

    await user.click(screen.getByRole("button", { name: "Save article" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Add at least one language.");
  });

  it("requires title, excerpt and body together for a language", async () => {
    const user = userEvent.setup();
    setup();
    await user.type(screen.getByLabelText("Slug"), "open-day");
    await user.type(screen.getByLabelText("Title (ar)"), "عنوان");

    await user.click(screen.getByRole("button", { name: "Save article" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Arabic (العربية): fill in the title, excerpt and body, or leave all three empty.",
    );
    expect(adminApi.createArticle).not.toHaveBeenCalled();
  });

  it("shows the API error and a generic error", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.createArticle).mockRejectedValueOnce(new ApiError(409, "Slug already in use"));
    setup();
    await user.type(screen.getByLabelText("Slug"), "open-day");
    await fillEnglish(user);

    await user.click(screen.getByRole("button", { name: "Save article" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Slug already in use");

    vi.mocked(adminApi.createArticle).mockRejectedValueOnce(new Error("offline"));
    await user.click(screen.getByRole("button", { name: "Save article" }));
    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("Something went wrong. Please try again."));
  });

  it("cancels, and applies the page's own validation when the browser's is bypassed", async () => {
    const user = userEvent.setup();
    const { onCancel } = setup();

    fireEvent.submit(screen.getByRole("button", { name: "Save article" }).closest("form") as HTMLFormElement);
    expect(screen.getByRole("alert")).toHaveTextContent("Add at least one language.");

    await user.click(screen.getByRole("button", { name: "Cancel" }));
    expect(onCancel).toHaveBeenCalledTimes(1);
  });
});

describe("AdminArticlesPage", () => {
  const draft = adminArticle({
    id: "ar2",
    slug: "open-day",
    status: "draft",
    translations: [{ locale: "de", title: "Tag der offenen Tür", excerpt: "x", body: "y" }],
  });
  const options = { url: "/admin/articles" };

  beforeEach(() => {
    vi.mocked(adminApi.listArticles).mockResolvedValue([adminArticle(), draft]);
  });

  it("lists articles with their title, date and languages", async () => {
    renderPage(<AdminArticlesPage />, options);

    expect(await screen.findByText("New term")).toBeInTheDocument();
    expect(screen.getAllByText("2026-11-12")).toHaveLength(2);
    // An article without an English title falls back to its first translation.
    expect(screen.getByText("Tag der offenen Tür")).toBeInTheDocument();
    expect(screen.getByText("de")).toBeInTheDocument();
  });

  it("shows an empty title for an article without translations", async () => {
    vi.mocked(adminApi.listArticles).mockResolvedValue([adminArticle({ translations: [] })]);

    renderPage(<AdminArticlesPage />, options);

    expect(await screen.findByText("new-term")).toBeInTheDocument();
  });

  it("filters by status and explains an empty result", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listArticles).mockResolvedValue([adminArticle()]);
    renderPage(<AdminArticlesPage />, options);
    await screen.findByText("new-term");

    await user.selectOptions(screen.getByLabelText("Filter by status"), "draft");

    expect(screen.getByText("No articles match this filter.")).toBeInTheDocument();
  });

  it("shows the error when the list cannot be loaded", async () => {
    vi.mocked(adminApi.listArticles).mockRejectedValue(new ApiError(500, "Articles unavailable"));

    renderPage(<AdminArticlesPage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Articles unavailable");
  });

  it("opens the form to create and to edit, and closes it on cancel", async () => {
    const user = userEvent.setup();
    renderPage(<AdminArticlesPage />, options);
    await screen.findByText("new-term");

    await user.click(screen.getByRole("button", { name: "New article" }));
    expect(screen.getByRole("heading", { name: "New article", level: 2 })).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Edit new-term" }));
    expect(screen.getByRole("heading", { name: "Edit new-term" })).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Cancel" }));
    expect(screen.queryByRole("heading", { name: "Edit new-term" })).not.toBeInTheDocument();
  });

  it("reloads and shows a notice after saving from the form", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateArticle).mockResolvedValue(adminArticle());
    renderPage(<AdminArticlesPage />, options);
    await user.click(await screen.findByRole("button", { name: "Edit new-term" }));

    await user.click(screen.getByRole("button", { name: "Save article" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Saved “new-term”.");
    await waitFor(() => expect(adminApi.listArticles).toHaveBeenCalledTimes(2));
  });

  it("publishes a draft and unpublishes a published article", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateArticle).mockResolvedValue(adminArticle());
    renderPage(<AdminArticlesPage />, options);

    await user.click(await screen.findByRole("button", { name: "Publish open-day" }));
    expect(adminApi.updateArticle).toHaveBeenLastCalledWith("ar2", expect.objectContaining({ status: "published" }));
    expect(await screen.findByRole("status")).toHaveTextContent("Published “open-day”.");

    await user.click(await screen.findByRole("button", { name: "Unpublish new-term" }));
    expect(adminApi.updateArticle).toHaveBeenLastCalledWith("ar1", expect.objectContaining({ status: "draft" }));
    expect(await screen.findByText("Moved “new-term” back to draft.")).toBeInTheDocument();
  });

  it("only offers deleting drafts, asks first, and can be cancelled", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.deleteArticle).mockResolvedValue(undefined);
    renderPage(<AdminArticlesPage />, options);
    await screen.findByText("new-term");
    expect(screen.queryByRole("button", { name: "Delete new-term" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Delete open-day" }));
    await user.click(screen.getByRole("button", { name: "Cancel" }));
    expect(adminApi.deleteArticle).not.toHaveBeenCalled();

    await user.click(screen.getByRole("button", { name: "Delete open-day" }));
    await user.click(screen.getByRole("button", { name: "Confirm delete open-day" }));

    expect(adminApi.deleteArticle).toHaveBeenCalledWith("ar2");
    expect(await screen.findByRole("status")).toHaveTextContent("Deleted “open-day”.");
  });

  it("shows the error when an action fails", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.deleteArticle).mockRejectedValue(new ApiError(409, "Article is linked"));
    renderPage(<AdminArticlesPage />, options);

    await user.click(await screen.findByRole("button", { name: "Delete open-day" }));
    await user.click(screen.getByRole("button", { name: "Confirm delete open-day" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Article is linked");

    vi.mocked(adminApi.updateArticle).mockRejectedValue(new Error("offline"));
    await user.click(screen.getByRole("button", { name: "Publish open-day" }));
    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("Something went wrong. Please try again."));
  });
});
