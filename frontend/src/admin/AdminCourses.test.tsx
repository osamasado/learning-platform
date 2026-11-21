import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { adminCourse } from "../test/adminFixtures";
import { renderPage } from "../test/render";
import { AdminCourseForm } from "./AdminCourseForm";
import { AdminCoursesPage } from "./AdminCoursesPage";

vi.mock("../api/admin", () => ({
  adminApi: {
    listCourses: vi.fn(),
    createCourse: vi.fn(),
    updateCourse: vi.fn(),
    deleteCourse: vi.fn(),
  },
}));

beforeEach(() => {
  for (const fn of Object.values(adminApi)) vi.mocked(fn).mockReset();
});

describe("AdminCourseForm", () => {
  function setup(course = null as ReturnType<typeof adminCourse> | null) {
    const onSaved = vi.fn();
    const onCancel = vi.fn();
    render(<AdminCourseForm course={course} onSaved={onSaved} onCancel={onCancel} />);
    return { onSaved, onCancel };
  }

  async function fillRequired(user: ReturnType<typeof userEvent.setup>) {
    await user.type(screen.getByLabelText("Slug"), "business-english");
    await user.type(screen.getByLabelText("Level"), "Intermediate");
    await user.type(screen.getByLabelText("Language taught"), "en");
  }

  it("creates a course from the filled-in languages only", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.createCourse).mockResolvedValue(adminCourse());
    const { onSaved } = setup();
    expect(screen.getByRole("heading", { name: "New course" })).toBeInTheDocument();
    await fillRequired(user);
    await user.clear(screen.getByLabelText("Duration (weeks)"));
    await user.type(screen.getByLabelText("Duration (weeks)"), "10");
    await user.type(screen.getByLabelText("Syllabus highlights"), "Meetings{enter}  Emails  {enter}{enter}Calls");
    await user.type(screen.getByLabelText("Title (en)"), "  Business English ");
    await user.type(screen.getByLabelText("Description (en)"), "For work.");

    await user.click(screen.getByRole("button", { name: "Save course" }));

    await waitFor(() =>
      expect(adminApi.createCourse).toHaveBeenCalledWith({
        slug: "business-english",
        status: "draft",
        level: "Intermediate",
        language: "en",
        durationWeeks: 10,
        syllabusHighlights: ["Meetings", "Emails", "Calls"],
        translations: [{ locale: "en", title: "Business English", description: "For work." }],
      }),
    );
    expect(onSaved).toHaveBeenCalledWith("Created “business-english”.");
  });

  it("edits an existing course, prefilled", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateCourse).mockResolvedValue(adminCourse());
    const { onSaved } = setup(adminCourse());
    expect(screen.getByRole("heading", { name: "Edit german-a1" })).toBeInTheDocument();
    expect(screen.getByLabelText("Slug")).toHaveValue("german-a1");
    expect(screen.getByLabelText("Duration (weeks)")).toHaveValue(12);
    expect(screen.getByLabelText("Title (en)")).toHaveValue("German A1");
    expect(screen.getByLabelText("Syllabus highlights")).toHaveValue("Greetings");

    await user.selectOptions(screen.getByLabelText("Status"), "draft");
    await user.click(screen.getByRole("button", { name: "Save course" }));

    await waitFor(() => expect(adminApi.updateCourse).toHaveBeenCalledWith("c1", expect.objectContaining({ status: "draft" })));
    expect(onSaved).toHaveBeenCalledWith("Saved “german-a1”.");
  });

  it("sets the text direction of each language's fields", () => {
    setup();

    expect(screen.getByLabelText("Title (ar)")).toHaveAttribute("dir", "rtl");
    expect(screen.getByLabelText("Title (de)")).toHaveAttribute("dir", "ltr");
  });

  it("asks for at least one language", async () => {
    const user = userEvent.setup();
    setup();
    await fillRequired(user);

    await user.click(screen.getByRole("button", { name: "Save course" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Add at least one language.");
    expect(adminApi.createCourse).not.toHaveBeenCalled();
  });

  it("rejects a language with only a title or only a description", async () => {
    const user = userEvent.setup();
    setup();
    await fillRequired(user);
    await user.type(screen.getByLabelText("Title (de)"), "Nur Titel");

    await user.click(screen.getByRole("button", { name: "Save course" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "German (Deutsch): fill in both the title and the description, or leave both empty.",
    );
    expect(adminApi.createCourse).not.toHaveBeenCalled();
  });

  it("shows the API error and re-enables the button", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.createCourse).mockRejectedValue(new ApiError(409, "Slug already in use"));
    setup();
    await fillRequired(user);
    await user.type(screen.getByLabelText("Title (en)"), "T");
    await user.type(screen.getByLabelText("Description (en)"), "D");

    await user.click(screen.getByRole("button", { name: "Save course" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Slug already in use");
    expect(screen.getByRole("button", { name: "Save course" })).toBeEnabled();
  });

  it("shows a generic error for unexpected failures", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.createCourse).mockRejectedValue(new Error("offline"));
    setup();
    await fillRequired(user);
    await user.type(screen.getByLabelText("Title (en)"), "T");
    await user.type(screen.getByLabelText("Description (en)"), "D");

    await user.click(screen.getByRole("button", { name: "Save course" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });

  it("cancels", async () => {
    const user = userEvent.setup();
    const { onCancel } = setup();

    await user.click(screen.getByRole("button", { name: "Cancel" }));

    expect(onCancel).toHaveBeenCalledTimes(1);
  });

  it("checks the page's own validation when the browser's is bypassed", () => {
    setup();

    fireEvent.submit(screen.getByRole("button", { name: "Save course" }).closest("form") as HTMLFormElement);

    expect(screen.getByRole("alert")).toHaveTextContent("Add at least one language.");
  });
});

describe("AdminCoursesPage", () => {
  const draft = adminCourse({ id: "c2", slug: "business-english", status: "draft", level: "Intermediate" });
  const options = { url: "/admin/courses" };

  beforeEach(() => {
    vi.mocked(adminApi.listCourses).mockResolvedValue([adminCourse(), draft]);
  });

  it("lists courses and filters them by status", async () => {
    const user = userEvent.setup();
    renderPage(<AdminCoursesPage />, options);

    expect(await screen.findByText("german-a1")).toBeInTheDocument();
    expect(screen.getByText("business-english")).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText("Filter by status"), "draft");

    expect(screen.queryByText("german-a1")).not.toBeInTheDocument();
    expect(screen.getByText("business-english")).toBeInTheDocument();
  });

  it("explains an empty filter result", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listCourses).mockResolvedValue([adminCourse()]);
    renderPage(<AdminCoursesPage />, options);
    await screen.findByText("german-a1");

    await user.selectOptions(screen.getByLabelText("Filter by status"), "draft");

    expect(screen.getByText("No courses match this filter.")).toBeInTheDocument();
  });

  it("shows the error when the list cannot be loaded", async () => {
    vi.mocked(adminApi.listCourses).mockRejectedValue(new ApiError(500, "Courses unavailable"));

    renderPage(<AdminCoursesPage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Courses unavailable");
  });

  it("opens the form to create and to edit, and closes it on cancel", async () => {
    const user = userEvent.setup();
    renderPage(<AdminCoursesPage />, options);
    await screen.findByText("german-a1");

    await user.click(screen.getByRole("button", { name: "New course" }));
    expect(screen.getByRole("heading", { name: "New course", level: 2 })).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Edit german-a1" }));
    expect(screen.getByRole("heading", { name: "Edit german-a1" })).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Cancel" }));
    expect(screen.queryByRole("heading", { name: "Edit german-a1" })).not.toBeInTheDocument();
  });

  it("reloads and shows a notice after saving from the form", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateCourse).mockResolvedValue(adminCourse());
    renderPage(<AdminCoursesPage />, options);
    await user.click(await screen.findByRole("button", { name: "Edit german-a1" }));

    await user.click(screen.getByRole("button", { name: "Save course" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Saved “german-a1”.");
    await waitFor(() => expect(adminApi.listCourses).toHaveBeenCalledTimes(2));
  });

  it("publishes a draft and unpublishes a published course", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateCourse).mockResolvedValue(adminCourse());
    renderPage(<AdminCoursesPage />, options);

    await user.click(await screen.findByRole("button", { name: "Publish business-english" }));
    expect(adminApi.updateCourse).toHaveBeenLastCalledWith("c2", expect.objectContaining({ status: "published", slug: "business-english" }));
    expect(await screen.findByRole("status")).toHaveTextContent("Published “business-english”.");

    await user.click(await screen.findByRole("button", { name: "Unpublish german-a1" }));
    expect(adminApi.updateCourse).toHaveBeenLastCalledWith("c1", expect.objectContaining({ status: "draft" }));
    expect(await screen.findByText("Moved “german-a1” back to draft.")).toBeInTheDocument();
  });

  it("only offers deleting drafts, and asks for confirmation first", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.deleteCourse).mockResolvedValue(undefined);
    renderPage(<AdminCoursesPage />, options);
    await screen.findByText("german-a1");
    expect(screen.queryByRole("button", { name: "Delete german-a1" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Delete business-english" }));
    expect(adminApi.deleteCourse).not.toHaveBeenCalled();
    await user.click(screen.getByRole("button", { name: "Cancel" }));
    expect(screen.getByRole("button", { name: "Delete business-english" })).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Delete business-english" }));
    await user.click(screen.getByRole("button", { name: "Confirm delete business-english" }));

    expect(adminApi.deleteCourse).toHaveBeenCalledWith("c2");
    expect(await screen.findByRole("status")).toHaveTextContent("Deleted “business-english”.");
  });

  it("shows the error when an action fails", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.deleteCourse).mockRejectedValue(new ApiError(409, "Course has enrollments"));
    renderPage(<AdminCoursesPage />, options);

    await user.click(await screen.findByRole("button", { name: "Delete business-english" }));
    await user.click(screen.getByRole("button", { name: "Confirm delete business-english" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Course has enrollments");
  });

  it("shows a generic error for unexpected action failures", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.updateCourse).mockRejectedValue(new Error("offline"));
    renderPage(<AdminCoursesPage />, options);

    await user.click(await screen.findByRole("button", { name: "Publish business-english" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });
});
