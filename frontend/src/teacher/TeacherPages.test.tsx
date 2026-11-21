import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { teacherApi } from "../api/teacher";
import { renderPage } from "../test/render";
import { currentUser } from "../test/studentFixtures";
import {
  calendarLesson,
  questionAnswer,
  submission,
  teacherAssignment,
  teacherAttempt,
  teacherCourseProgress,
  teacherDashboard,
  teacherLesson,
} from "../test/teacherFixtures";
import { TeacherCalendarPage } from "./TeacherCalendarPage";
import { TeacherCoursePage } from "./TeacherCoursePage";
import { TeacherDashboardPage } from "./TeacherDashboardPage";
import { TeacherGradingPage } from "./TeacherGradingPage";
import { TeacherLayout } from "./TeacherLayout";
import { TeacherSubmissionsPage } from "./TeacherSubmissionsPage";

vi.mock("../api/teacher", () => ({
  teacherApi: {
    listCourses: vi.fn(),
    listCalendarLessons: vi.fn(),
    getDashboard: vi.fn(),
    getCourseProgress: vi.fn(),
    listLessons: vi.fn(),
    listLessonAssignments: vi.fn(),
    listSubmissions: vi.fn(),
    getAttempt: vi.fn(),
    gradeAttempt: vi.fn(),
    signedMediaUrl: vi.fn(),
  },
}));

vi.mock("../auth/AuthContext", () => ({
  useAuth: () => ({ user: currentUser({ fullName: "Dev Teacher", role: "teacher" }), logout: vi.fn() }),
}));

beforeEach(() => {
  for (const fn of Object.values(teacherApi)) vi.mocked(fn).mockReset();
});

afterEach(() => {
  vi.useRealTimers();
});

describe("TeacherLayout", () => {
  it("wraps the teacher area in the portal shell", () => {
    renderPage(<TeacherLayout />, { url: "/teacher" });

    expect(screen.getByText("Teacher", { selector: ".portal-header__portal" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Dashboard" })).toHaveAttribute("aria-current", "page");
    expect(screen.getByRole("link", { name: "Calendar" })).toHaveAttribute("href", "/teacher/calendar");
  });
});

describe("TeacherDashboardPage", () => {
  beforeEach(() => {
    vi.mocked(teacherApi.listCalendarLessons).mockResolvedValue([]);
  });

  it("summarises the teacher's workload", async () => {
    vi.mocked(teacherApi.getDashboard).mockResolvedValue(teacherDashboard());
    vi.mocked(teacherApi.listCalendarLessons).mockResolvedValue([calendarLesson(), calendarLesson({ id: "l2" })]);

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    const summary = await screen.findByRole("list", { name: "Summary" }).catch(() => null);
    const stats = summary ?? (await screen.findByText("Active courses")).closest("dl");
    expect(within(stats as HTMLElement).getByText("Active courses").nextElementSibling).toHaveTextContent("1");
    expect(within(stats as HTMLElement).getByText("Student enrolments").nextElementSibling).toHaveTextContent("2");
    expect(within(stats as HTMLElement).getByText("Assignments to grade").nextElementSibling).toHaveTextContent("1");
    await waitFor(() =>
      expect(within(stats as HTMLElement).getByText("Lessons today").nextElementSibling).toHaveTextContent("2"),
    );
  });

  it("lists today's lessons with cancelled and draft markers", async () => {
    vi.mocked(teacherApi.getDashboard).mockResolvedValue(teacherDashboard());
    vi.mocked(teacherApi.listCalendarLessons).mockResolvedValue([
      calendarLesson({ id: "a", title: "Greetings", status: "cancelled" }),
      calendarLesson({ id: "b", title: "Numbers", status: "draft" }),
      calendarLesson({ id: "c", title: "Verbs" }),
    ]);

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    expect(await screen.findByText("Cancelled")).toBeInTheDocument();
    expect(screen.getByText("Draft")).toBeInTheDocument();
    expect(screen.getByText("Verbs")).toBeInTheDocument();
  });

  it("asks the API for today's range only", async () => {
    vi.mocked(teacherApi.getDashboard).mockResolvedValue(teacherDashboard());

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    await screen.findByText("You have no lessons scheduled today.");
    const [from, to] = vi.mocked(teacherApi.listCalendarLessons).mock.calls[0];
    expect(new Date(to).getTime() - new Date(from).getTime()).toBeGreaterThanOrEqual(23 * 3600 * 1000);
    expect(new Date(to).getTime() - new Date(from).getTime()).toBeLessThanOrEqual(25 * 3600 * 1000);
  });

  it("shows assigned courses and the submissions waiting for grading", async () => {
    vi.mocked(teacherApi.getDashboard).mockResolvedValue(teacherDashboard());

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    expect(await screen.findByRole("link", { name: "German A1" })).toHaveAttribute("href", "/teacher/courses/c1");
    expect(screen.getByText("40%")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Pending grading (1)" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Grade.*Sam Student's attempt/ })).toHaveAttribute(
      "href",
      "/teacher/attempts/t1",
    );
  });

  it("explains when only the oldest submissions are listed", async () => {
    vi.mocked(teacherApi.getDashboard).mockResolvedValue(teacherDashboard({ pendingGradingTotal: 12 }));

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    expect(await screen.findByText(/Showing the oldest 1 of 12/)).toBeInTheDocument();
  });

  it("handles a teacher with nothing assigned or pending", async () => {
    vi.mocked(teacherApi.getDashboard).mockResolvedValue(
      teacherDashboard({ courses: [], pendingSubmissions: [], pendingGradingTotal: 0 }),
    );

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    expect(await screen.findByText("You are not assigned to any course yet.")).toBeInTheDocument();
    expect(screen.getByText("Nothing is waiting for grading.")).toBeInTheDocument();
  });

  it("shows API errors for lessons and for the dashboard", async () => {
    vi.mocked(teacherApi.listCalendarLessons).mockRejectedValue(new ApiError(500, "Lessons unavailable"));
    vi.mocked(teacherApi.getDashboard).mockRejectedValue(new ApiError(500, "Dashboard unavailable"));

    renderPage(<TeacherDashboardPage />, { url: "/teacher" });

    expect(await screen.findByText("Lessons unavailable")).toBeInTheDocument();
    expect(await screen.findByText("Dashboard unavailable")).toBeInTheDocument();
  });
});

describe("TeacherCoursePage", () => {
  const options = { url: "/teacher/courses/c1", path: "/teacher/courses/:courseId" };

  it("shows each student's progress and the course's lessons with assignments", async () => {
    vi.mocked(teacherApi.getCourseProgress).mockResolvedValue(teacherCourseProgress());
    vi.mocked(teacherApi.listLessons).mockResolvedValue([teacherLesson()]);
    vi.mocked(teacherApi.listLessonAssignments).mockResolvedValue([
      teacherAssignment(),
      teacherAssignment({ id: "a2", title: "Draft quiz", status: "draft" }),
    ]);

    renderPage(<TeacherCoursePage />, options);

    expect(await screen.findByRole("heading", { level: 1, name: "German A1" })).toBeInTheDocument();
    expect(screen.getByText("3 lessons · 2 required assignments")).toBeInTheDocument();
    const sam = screen.getByText("Sam Student").closest("tr") as HTMLElement;
    expect(within(sam).getByText("1 / 3 (33%)")).toBeInTheDocument();
    expect(within(sam).getByText("1 / 2")).toBeInTheDocument();
    const kim = screen.getByText("Kim Student").closest("tr") as HTMLElement;
    expect(within(kim).getByText("—")).toBeInTheDocument();

    expect(await screen.findByText("1. Greetings")).toBeInTheDocument();
    expect(await screen.findByRole("link", { name: /Submissions.*Quiz 1/ })).toHaveAttribute(
      "href",
      "/teacher/assignments/a1/submissions",
    );
    expect(screen.getAllByRole("link", { name: /Submissions/ })).toHaveLength(1);
  });

  it("handles empty students, lessons and assignments", async () => {
    vi.mocked(teacherApi.getCourseProgress).mockResolvedValue(teacherCourseProgress({ students: [] }));
    vi.mocked(teacherApi.listLessons).mockResolvedValue([]);

    renderPage(<TeacherCoursePage />, options);

    expect(await screen.findByText("No student is actively enrolled yet.")).toBeInTheDocument();
    expect(await screen.findByText("This course has no lessons yet.")).toBeInTheDocument();
  });

  it("says when a lesson has no assignments", async () => {
    vi.mocked(teacherApi.getCourseProgress).mockResolvedValue(teacherCourseProgress());
    vi.mocked(teacherApi.listLessons).mockResolvedValue([teacherLesson()]);
    vi.mocked(teacherApi.listLessonAssignments).mockResolvedValue([]);

    renderPage(<TeacherCoursePage />, options);

    expect(await screen.findByText("No assignments.")).toBeInTheDocument();
  });

  it("shows errors for the course, lessons and assignments", async () => {
    vi.mocked(teacherApi.getCourseProgress).mockRejectedValue(new ApiError(403, "Not your course"));
    vi.mocked(teacherApi.listLessons).mockRejectedValue(new ApiError(403, "Not your course"));

    renderPage(<TeacherCoursePage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Not your course");
  });

  it("shows lesson and assignment loading errors once the course loaded", async () => {
    vi.mocked(teacherApi.getCourseProgress).mockResolvedValue(teacherCourseProgress());
    vi.mocked(teacherApi.listLessons).mockResolvedValueOnce([teacherLesson()]);
    vi.mocked(teacherApi.listLessonAssignments).mockRejectedValue(new ApiError(500, "Assignments unavailable"));

    renderPage(<TeacherCoursePage />, options);

    expect(await screen.findByText("Assignments unavailable")).toBeInTheDocument();
  });

  it("shows a lessons error without hiding the student table", async () => {
    vi.mocked(teacherApi.getCourseProgress).mockResolvedValue(teacherCourseProgress());
    vi.mocked(teacherApi.listLessons).mockRejectedValue(new ApiError(500, "Lessons unavailable"));

    renderPage(<TeacherCoursePage />, options);

    expect(await screen.findByText("Lessons unavailable")).toBeInTheDocument();
    expect(screen.getByText("Sam Student")).toBeInTheDocument();
  });
});

describe("TeacherSubmissionsPage", () => {
  const options = { url: "/teacher/assignments/a1/submissions", path: "/teacher/assignments/:assignmentId/submissions" };

  it("starts with the submissions waiting for grading", async () => {
    vi.mocked(teacherApi.listSubmissions).mockResolvedValue([submission()]);

    renderPage(<TeacherSubmissionsPage />, options);

    expect(await screen.findByText("Sam Student")).toBeInTheDocument();
    expect(teacherApi.listSubmissions).toHaveBeenCalledWith("a1", "submitted");
    expect(screen.getByText("Waiting (2 to score)")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Grade.*Sam Student's attempt/ })).toHaveAttribute(
      "href",
      "/teacher/attempts/t1",
    );
  });

  it("filters by status and reloads", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.listSubmissions).mockResolvedValue([
      submission({ status: "graded", score: 8, pendingAnswers: 0 }),
    ]);
    renderPage(<TeacherSubmissionsPage />, options);
    await screen.findByText("Sam Student");

    await user.selectOptions(screen.getByLabelText("Show"), "graded");
    await waitFor(() => expect(teacherApi.listSubmissions).toHaveBeenLastCalledWith("a1", "graded"));
    expect(within(await screen.findByRole("table")).getByText("Graded")).toBeInTheDocument();
    expect(screen.getByText("8 / 10")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Review/ })).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText("Show"), "all");
    await waitFor(() => expect(teacherApi.listSubmissions).toHaveBeenLastCalledWith("a1", undefined));
  });

  it("shows an empty message and an error", async () => {
    vi.mocked(teacherApi.listSubmissions).mockResolvedValueOnce([]);
    const { unmount } = renderPage(<TeacherSubmissionsPage />, options);
    expect(await screen.findByText("No submissions to show.")).toBeInTheDocument();
    unmount();

    vi.mocked(teacherApi.listSubmissions).mockRejectedValueOnce(new ApiError(403, "Not your assignment"));
    renderPage(<TeacherSubmissionsPage />, options);
    expect(await screen.findByRole("alert")).toHaveTextContent("Not your assignment");
  });
});

describe("TeacherGradingPage", () => {
  const options = { url: "/teacher/attempts/t1", path: "/teacher/attempts/:attemptId" };
  const gradingAttempt = () =>
    teacherAttempt({
      questions: [
        questionAnswer({
          questionId: "q1",
          questionType: "single_choice",
          prompt: "Pick one",
          autoGraded: true,
          selectedOptions: ["Hallo"],
          textResponse: null,
          correct: true,
          score: 2,
        }),
        questionAnswer({ questionId: "q2", prompt: "Say hello", points: 3 }),
        questionAnswer({ questionId: "q3", prompt: "Skipped", answered: false, textResponse: null }),
        questionAnswer({
          questionId: "q4",
          questionType: "file_upload",
          prompt: "Upload",
          textResponse: null,
          mediaAssetId: "m1",
          fileName: "notes.pdf",
        }),
      ],
    });

  it("shows the student, the answers and how each was graded", async () => {
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());

    renderPage(<TeacherGradingPage />, options);

    expect(await screen.findByRole("heading", { level: 1, name: /Sam Student — attempt 1/ })).toBeInTheDocument();
    expect(screen.getByText(/Waiting for grading/)).toBeInTheDocument();
    expect(screen.getByText("Score — / 10")).toBeInTheDocument();
    expect(screen.getByText("Hallo")).toBeInTheDocument();
    expect(screen.getByText("Guten Tag")).toBeInTheDocument();
    expect(screen.getByText("Not answered")).toBeInTheDocument();
    expect(screen.getByText(/Graded automatically: correct/)).toBeInTheDocument();
    expect(screen.getByText("An unanswered question cannot be scored.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Open notes.pdf" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "← Back to submissions" })).toHaveAttribute(
      "href",
      "/teacher/assignments/a1/submissions",
    );
  });

  it("links back to the dashboard while the attempt is loading", () => {
    vi.mocked(teacherApi.getAttempt).mockReturnValue(new Promise(() => undefined));

    renderPage(<TeacherGradingPage />, options);

    expect(screen.getByRole("link", { name: "← Back to submissions" })).toHaveAttribute("href", "/teacher");
    expect(screen.getByRole("status")).toHaveTextContent("Loading attempt…");
  });

  it("sends only the scores and feedback the teacher changed", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    vi.mocked(teacherApi.gradeAttempt).mockResolvedValue(teacherAttempt({ status: "graded", score: 5 }));
    renderPage(<TeacherGradingPage />, options);

    await user.type(await screen.findByLabelText("Score (0 to 3)"), "2.5");
    await user.type(screen.getAllByLabelText("Feedback for this answer")[1], "Nice");
    await user.type(screen.getByLabelText("Overall feedback"), "Well done");
    await user.click(screen.getByRole("button", { name: "Save grade" }));

    await waitFor(() =>
      expect(teacherApi.gradeAttempt).toHaveBeenCalledWith("t1", {
        feedback: "Well done",
        answers: [{ questionId: "q2", score: 2.5, feedback: "Nice" }],
      }),
    );
    expect(await screen.findByRole("status")).toHaveTextContent("Grade saved. The student can now see the result.");
  });

  it("says when some answers still need a score", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    vi.mocked(teacherApi.gradeAttempt).mockResolvedValue(teacherAttempt({ status: "submitted" }));
    renderPage(<TeacherGradingPage />, options);

    await user.type(await screen.findByLabelText("Overall feedback"), "Partial");
    await user.click(screen.getByRole("button", { name: "Save grade" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Some answers still need a score");
  });

  it("does not call the API when nothing changed", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    renderPage(<TeacherGradingPage />, options);

    await user.click(await screen.findByRole("button", { name: "Save grade" }));

    expect(screen.getByRole("status")).toHaveTextContent("There are no changes to save.");
    expect(teacherApi.gradeAttempt).not.toHaveBeenCalled();
  });

  it("rejects a score outside the question's points", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    renderPage(<TeacherGradingPage />, options);
    await user.type(await screen.findByLabelText("Score (0 to 3)"), "9");

    // Browsers block a native submit for an out-of-range number input; submitting the form directly
    // checks the page's own validation, which also covers clients that skip native validation.
    fireEvent.submit(screen.getByRole("button", { name: "Save grade" }).closest("form") as HTMLFormElement);

    expect(await screen.findByRole("alert")).toHaveTextContent('The score for "Say hello" must be between 0 and 3.');
    expect(teacherApi.gradeAttempt).not.toHaveBeenCalled();
  });

  it("lets the browser stop an out-of-range score before submitting", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    renderPage(<TeacherGradingPage />, options);
    const score = await screen.findByLabelText("Score (0 to 3)");
    await user.type(score, "9");

    await user.click(screen.getByRole("button", { name: "Save grade" }));

    expect(score).toBeInvalid();
    expect(teacherApi.gradeAttempt).not.toHaveBeenCalled();
  });

  it("refuses to score an unanswered question", async () => {
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(
      teacherAttempt({
        questions: [questionAnswer({ questionId: "q9", prompt: "Skipped", answered: false, textResponse: null, score: 1 })],
      }),
    );
    renderPage(<TeacherGradingPage />, options);
    await screen.findByText("An unanswered question cannot be scored.");

    fireEvent.submit(screen.getByRole("button", { name: "Save grade" }).closest("form") as HTMLFormElement);

    expect(await screen.findByRole("alert")).toHaveTextContent('Question "Skipped" was not answered, so it cannot be scored.');
  });

  it("shows the API error when saving fails", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    vi.mocked(teacherApi.gradeAttempt).mockRejectedValue(new ApiError(409, "Attempt changed"));
    renderPage(<TeacherGradingPage />, options);

    await user.type(await screen.findByLabelText("Overall feedback"), "Hi");
    await user.click(screen.getByRole("button", { name: "Save grade" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Attempt changed");
    expect(screen.getByRole("button", { name: "Save grade" })).toBeEnabled();
  });

  it("shows a generic error for unexpected save failures", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    vi.mocked(teacherApi.gradeAttempt).mockRejectedValue(new Error("offline"));
    renderPage(<TeacherGradingPage />, options);

    await user.type(await screen.findByLabelText("Overall feedback"), "Hi");
    await user.click(screen.getByRole("button", { name: "Save grade" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });

  it("shows the error when the file link cannot be created", async () => {
    const user = userEvent.setup();
    vi.mocked(teacherApi.getAttempt).mockResolvedValue(gradingAttempt());
    vi.mocked(teacherApi.signedMediaUrl).mockRejectedValue(new ApiError(404, "File missing"));
    renderPage(<TeacherGradingPage />, options);

    await user.click(await screen.findByRole("button", { name: "Open notes.pdf" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("File missing");
    expect(teacherApi.signedMediaUrl).toHaveBeenCalledWith("m1");
  });

  it("shows the API error when the attempt cannot be loaded", async () => {
    vi.mocked(teacherApi.getAttempt).mockRejectedValue(new ApiError(403, "Not your assignment"));

    renderPage(<TeacherGradingPage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Not your assignment");
  });
});

describe("TeacherCalendarPage", () => {
  it("shows the lesson calendar with the course of each lesson", async () => {
    vi.mocked(teacherApi.listCalendarLessons).mockResolvedValue([
      calendarLesson({ startsAt: new Date().toISOString().slice(0, 10) + "T10:00:00" }),
    ]);

    renderPage(<TeacherCalendarPage />, { url: "/teacher/calendar" });

    expect(screen.getByRole("heading", { level: 1, name: "Lesson calendar" })).toBeInTheDocument();
    expect(await screen.findByRole("table")).toBeInTheDocument();
    expect(teacherApi.listCalendarLessons).toHaveBeenCalledTimes(1);
  });
});
