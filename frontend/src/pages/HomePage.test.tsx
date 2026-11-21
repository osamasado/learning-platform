import { screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { coursesApi } from "../api/courses";
import { renderPage } from "../test/render";
import { course } from "../test/fixtures";
import { HomePage } from "./HomePage";

vi.mock("../api/courses", () => ({ coursesApi: { list: vi.fn(), getBySlug: vi.fn() } }));

beforeEach(() => {
  vi.mocked(coursesApi.list).mockReset().mockResolvedValue([]);
});

describe("HomePage", () => {
  it("shows the hero with its two calls to action", async () => {
    renderPage(<HomePage />);

    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent("Learn a language with a real teacher");
    expect(screen.getByRole("link", { name: "Browse courses" })).toHaveAttribute("href", "/courses");
    expect(screen.getAllByRole("link", { name: "Book a free trial lesson" })[0]).toHaveAttribute("href", "/trial");
    await screen.findByRole("heading", { name: "Why learn with us" });
  });

  it("lists the four benefits", async () => {
    renderPage(<HomePage />);

    const section = (await screen.findByRole("heading", { name: "Why learn with us" })).closest("section");
    expect(within(section as HTMLElement).getAllByRole("heading", { level: 3 })).toHaveLength(4);
  });

  it("features at most three courses and links to each", async () => {
    vi.mocked(coursesApi.list).mockResolvedValue([
      course({ slug: "a", title: "Course A" }),
      course({ slug: "b", title: "Course B", level: "Intermediate" }),
      course({ slug: "c", title: "Course C" }),
      course({ slug: "d", title: "Course D" }),
    ]);

    renderPage(<HomePage />);

    expect(await screen.findByRole("heading", { name: "Course A" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Course C" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Course D" })).not.toBeInTheDocument();
    expect(screen.getByText("Intermediate")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /View course.*Course A/ })).toHaveAttribute("href", "/courses/a");
    expect(screen.getByRole("link", { name: "View all courses" })).toHaveAttribute("href", "/courses");
  });

  it("omits the courses section when there are none", async () => {
    renderPage(<HomePage />);

    await screen.findByRole("heading", { name: "Why learn with us" });
    expect(screen.queryByRole("heading", { name: "Our courses" })).not.toBeInTheDocument();
  });

  it("asks the API for courses in the active language", async () => {
    localStorage.setItem("locale", "de");

    renderPage(<HomePage />);

    await screen.findByRole("heading", { name: "Warum bei uns lernen" });
    expect(coursesApi.list).toHaveBeenCalledWith("de");
  });
});
