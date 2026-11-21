import { screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { coursesApi } from "../api/courses";
import { course, courseDetail } from "../test/fixtures";
import { renderPage } from "../test/render";
import { CourseDetailPage } from "./CourseDetailPage";
import { CoursesPage } from "./CoursesPage";

vi.mock("../api/courses", () => ({ coursesApi: { list: vi.fn(), getBySlug: vi.fn() } }));

beforeEach(() => {
  vi.mocked(coursesApi.list).mockReset();
  vi.mocked(coursesApi.getBySlug).mockReset();
});

describe("CoursesPage", () => {
  it("shows a loading status, then the course cards", async () => {
    vi.mocked(coursesApi.list).mockResolvedValue([
      course({ slug: "german-a1", title: "German A1", durationWeeks: 12 }),
      course({ slug: "business-english", title: "Business English", level: "Intermediate", durationWeeks: 1 }),
    ]);

    renderPage(<CoursesPage />, { url: "/courses" });
    expect(screen.getByRole("status")).toHaveTextContent("Loading courses…");

    expect(await screen.findByRole("heading", { level: 1, name: "Courses" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "German A1" })).toHaveAttribute("href", "/courses/german-a1");
    expect(screen.getByText("12 weeks")).toBeInTheDocument();
    expect(screen.getByText("1 week")).toBeInTheDocument();
    expect(screen.getByText("Intermediate")).toBeInTheDocument();
  });

  it("shows an empty message when nothing is published", async () => {
    vi.mocked(coursesApi.list).mockResolvedValue([]);

    renderPage(<CoursesPage />, { url: "/courses" });

    expect(await screen.findByText("No courses are published yet. Check back soon.")).toBeInTheDocument();
  });

  it("shows the API error", async () => {
    vi.mocked(coursesApi.list).mockRejectedValue(new ApiError(500, "Courses are unavailable"));

    renderPage(<CoursesPage />, { url: "/courses" });

    expect(await screen.findByRole("alert")).toHaveTextContent("Courses are unavailable");
  });

  it("sets the page title", async () => {
    vi.mocked(coursesApi.list).mockResolvedValue([]);

    renderPage(<CoursesPage />, { url: "/courses" });

    await screen.findByText("No courses are published yet. Check back soon.");
    expect(document.title).toBe("Courses | Learning Platform");
  });
});

describe("CourseDetailPage", () => {
  const options = { url: "/courses/german-a1", path: "/courses/:slug" };

  it("shows the course with its syllabus and a trial link", async () => {
    vi.mocked(coursesApi.getBySlug).mockResolvedValue(courseDetail());

    renderPage(<CourseDetailPage />, options);
    expect(screen.getByRole("status")).toHaveTextContent("Loading course…");

    expect(await screen.findByRole("heading", { level: 1, name: "German A1" })).toBeInTheDocument();
    expect(coursesApi.getBySlug).toHaveBeenCalledWith("german-a1", "en");
    expect(screen.getByText("German")).toBeInTheDocument();
    expect(screen.getByText("12 weeks")).toBeInTheDocument();
    expect(screen.getByText("Greetings")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Book a free trial for this course" })).toHaveAttribute("href", "/trial");
    expect(document.title).toBe("German A1 | Learning Platform");
  });

  it("shows the error and keeps the page out of search indexes", async () => {
    vi.mocked(coursesApi.getBySlug).mockRejectedValue(new ApiError(404, "Course not found"));

    renderPage(<CourseDetailPage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Course not found");
    await waitFor(() =>
      expect(document.head.querySelector<HTMLMetaElement>('meta[name="robots"]')?.content).toBe("noindex, nofollow"),
    );
  });
});
