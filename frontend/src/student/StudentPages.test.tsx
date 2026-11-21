import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { studentApi } from "../api/student";
import { renderPage } from "../test/render";
import {
  assignmentProgress,
  attempt,
  courseProgress,
  courseSummary,
  currentUser,
  lesson,
  lessonContent,
  question,
  studentAssignment,
} from "../test/studentFixtures";
import { StudentAssignmentPage } from "./StudentAssignmentPage";
import { StudentCoursePage } from "./StudentCoursePage";
import { StudentDashboardPage } from "./StudentDashboardPage";
import { StudentLayout } from "./StudentLayout";
import { StudentLessonPage } from "./StudentLessonPage";

vi.mock("../api/student", () => ({
  studentApi: {
    listCourses: vi.fn(),
    getCourseProgress: vi.fn(),
    getLesson: vi.fn(),
    completeLesson: vi.fn(),
    listLessonAssignments: vi.fn(),
    signedMediaUrl: vi.fn(),
    getAssignment: vi.fn(),
    listAttempts: vi.fn(),
    startAttempt: vi.fn(),
    saveAnswers: vi.fn(),
    submitAttempt: vi.fn(),
    uploadAnswerFile: vi.fn(),
    removeAnswerFile: vi.fn(),
  },
}));

let signedIn = currentUser();
vi.mock("../auth/AuthContext", () => ({ useAuth: () => ({ user: signedIn, logout: vi.fn() }) }));

beforeEach(() => {
  signedIn = currentUser();
  for (const fn of Object.values(studentApi)) vi.mocked(fn).mockReset();
});

describe("StudentLayout", () => {
  it("wraps the student area in the portal shell", () => {
    renderPage(<StudentLayout />, { url: "/student" });

    expect(screen.getByText("Student", { selector: ".portal-header__portal" })).toBeInTheDocument();
    expect(screen.getByRole("navigation", { name: "Student navigation" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "My courses" })).toHaveAttribute("aria-current", "page");
  });
});

describe("StudentDashboardPage", () => {
  it("greets the student and offers to continue the next lesson", async () => {
    vi.mocked(studentApi.listCourses).mockResolvedValue([courseSummary()]);

    renderPage(<StudentDashboardPage />, { url: "/student" });
    expect(screen.getByRole("status")).toHaveTextContent("Loading your courses…");

    expect(await screen.findByRole("heading", { name: "Welcome back, Dev" })).toBeInTheDocument();
    const continueCard = screen.getByRole("region", { name: "Continue learning" });
    expect(within(continueCard).getByText("Greetings")).toBeInTheDocument();
    expect(within(continueCard).getByRole("link", { name: /Continue/ })).toHaveAttribute("href", "/student/lessons/l1");
  });

  it("shows progress for each course with text, not colour alone", async () => {
    vi.mocked(studentApi.listCourses).mockResolvedValue([courseSummary({ completedLessons: 1, totalLessons: 3 })]);

    renderPage(<StudentDashboardPage />, { url: "/student" });

    expect(await screen.findByRole("link", { name: "German A1" })).toHaveAttribute("href", "/student/courses/c1");
    expect(screen.getByRole("progressbar", { name: "Progress in German A1" })).toHaveAttribute("aria-valuenow", "33");
    expect(screen.getByText("1 of 3 lessons completed")).toBeInTheDocument();
  });

  it("congratulates a student who finished every lesson, and has no continue card", async () => {
    vi.mocked(studentApi.listCourses).mockResolvedValue([
      courseSummary({ completedLessons: 3, totalLessons: 3, percentComplete: 100, nextLesson: null }),
    ]);

    renderPage(<StudentDashboardPage />, { url: "/student" });

    expect(await screen.findByText("You have completed every lesson.")).toBeInTheDocument();
    expect(screen.queryByRole("region", { name: "Continue learning" })).not.toBeInTheDocument();
  });

  it("says so when no lesson is open", async () => {
    vi.mocked(studentApi.listCourses).mockResolvedValue([courseSummary({ nextLesson: null, completedLessons: 0 })]);

    renderPage(<StudentDashboardPage />, { url: "/student" });

    expect(await screen.findByText("No lesson is open right now.")).toBeInTheDocument();
  });

  it("explains an empty enrolment list", async () => {
    vi.mocked(studentApi.listCourses).mockResolvedValue([]);

    renderPage(<StudentDashboardPage />, { url: "/student" });

    expect(await screen.findByText(/You are not enrolled in an active course yet/)).toBeInTheDocument();
  });

  it("shows the API error", async () => {
    vi.mocked(studentApi.listCourses).mockRejectedValue(new ApiError(500, "Courses unavailable"));

    renderPage(<StudentDashboardPage />, { url: "/student" });

    expect(await screen.findByRole("alert")).toHaveTextContent("Courses unavailable");
  });

  it("greets without a name when the user has none", async () => {
    signedIn = currentUser({ fullName: "" });
    vi.mocked(studentApi.listCourses).mockResolvedValue([]);

    renderPage(<StudentDashboardPage />, { url: "/student" });

    expect(await screen.findByRole("heading", { name: "Welcome back" })).toBeInTheDocument();
  });
});

describe("StudentCoursePage", () => {
  const options = { url: "/student/courses/c1", path: "/student/courses/:courseId" };

  it("lists lessons, linking only the unlocked ones, with their status", async () => {
    vi.mocked(studentApi.getCourseProgress).mockResolvedValue(courseProgress());

    renderPage(<StudentCoursePage />, options);

    expect(await screen.findByRole("heading", { level: 1, name: "German A1" })).toBeInTheDocument();
    expect(studentApi.getCourseProgress).toHaveBeenCalledWith("c1");
    expect(screen.getByRole("link", { name: "Greetings" })).toHaveAttribute("href", "/student/lessons/l1");
    expect(screen.queryByRole("link", { name: "Numbers" })).not.toBeInTheDocument();
    expect(screen.getByText("Complete the previous lesson first")).toBeInTheDocument();
    expect(screen.getByText("Not started")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "← My courses" })).toHaveAttribute("href", "/student");
  });

  it("shows assignment status, score, pass mark and attempts", async () => {
    vi.mocked(studentApi.getCourseProgress).mockResolvedValue(
      courseProgress({ assignments: [assignmentProgress({ requiredToUnlock: true })] }),
    );

    renderPage(<StudentCoursePage />, options);

    const row = (await screen.findByRole("link", { name: "Quiz 1" })).closest("tr") as HTMLElement;
    expect(within(row).getByText("(required to unlock)")).toBeInTheDocument();
    expect(within(row).getByText("Greetings")).toBeInTheDocument();
    expect(within(row).getByText("Passed")).toBeInTheDocument();
    expect(within(row).getByText(/8 \/ 10/)).toBeInTheDocument();
    expect(within(row).getByText("1 / 3")).toBeInTheDocument();
  });

  it("shows a dash for an assignment without a score", async () => {
    vi.mocked(studentApi.getCourseProgress).mockResolvedValue(
      courseProgress({ assignments: [assignmentProgress({ status: "not_started", score: null, passed: false })] }),
    );

    renderPage(<StudentCoursePage />, options);

    expect(await screen.findByText("—")).toBeInTheDocument();
  });

  it("handles a course with no lessons or assignments", async () => {
    vi.mocked(studentApi.getCourseProgress).mockResolvedValue(courseProgress({ lessons: [], assignments: [] }));

    renderPage(<StudentCoursePage />, options);

    expect(await screen.findByText("This course has no lessons yet.")).toBeInTheDocument();
    expect(screen.getByText("No assignments are open yet.")).toBeInTheDocument();
  });

  it("shows the API error", async () => {
    vi.mocked(studentApi.getCourseProgress).mockRejectedValue(new ApiError(403, "Not enrolled"));

    renderPage(<StudentCoursePage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Not enrolled");
  });
});

describe("StudentLessonPage", () => {
  const options = { url: "/student/lessons/l1", path: "/student/lessons/:lessonId" };

  function mockLesson(overrides: Record<string, unknown> = {}) {
    vi.mocked(studentApi.getLesson).mockResolvedValue({
      lesson: lesson({ description: "Say hello", startsAt: "2026-12-01T10:00:00Z" }),
      meetingUrl: "https://meet.example.com/room",
      contents: [lessonContent()],
      ...overrides,
    });
    vi.mocked(studentApi.listLessonAssignments).mockResolvedValue([]);
  }

  it("shows the lesson, its content and the live-lesson link", async () => {
    mockLesson();

    renderPage(<StudentLessonPage />, options);

    expect(await screen.findByRole("heading", { level: 1, name: "Greetings" })).toBeInTheDocument();
    expect(screen.getByText("Say hello")).toBeInTheDocument();
    expect(screen.getByText(/Scheduled:/)).toBeInTheDocument();
    expect(screen.getByText("Hallo!")).toBeInTheDocument();
    const join = screen.getByRole("link", { name: "Join live lesson" });
    expect(join).toHaveAttribute("href", "https://meet.example.com/room");
    expect(join).toHaveAttribute("rel", "noopener noreferrer");
    expect(screen.getByRole("link", { name: "← Back to course" })).toHaveAttribute("href", "/student/courses/c1");
  });

  it("hides an unsafe meeting link", async () => {
    mockLesson({ meetingUrl: "javascript:alert(1)" });

    renderPage(<StudentLessonPage />, options);

    await screen.findByRole("heading", { level: 1, name: "Greetings" });
    expect(screen.queryByRole("link", { name: "Join live lesson" })).not.toBeInTheDocument();
  });

  it("says when a lesson has no content or assignments", async () => {
    mockLesson({ contents: [] });

    renderPage(<StudentLessonPage />, options);

    expect(await screen.findByText("This lesson has no content yet.")).toBeInTheDocument();
    expect(await screen.findByText("This lesson has no assignments.")).toBeInTheDocument();
  });

  it("lists assignments with due date, attempts, pass mark and result", async () => {
    mockLesson();
    vi.mocked(studentApi.listLessonAssignments).mockResolvedValue([
      {
        id: "a1",
        lessonId: "l1",
        title: "Quiz 1",
        instructions: null,
        dueAt: "2026-12-05T10:00:00Z",
        maxAttempts: 3,
        attemptsUsed: 1,
        requiredToUnlock: true,
        maxScore: 10,
        passPercentage: 60,
        score: 8,
        passed: true,
      },
    ]);

    renderPage(<StudentLessonPage />, options);

    expect(await screen.findByRole("link", { name: "Quiz 1" })).toHaveAttribute("href", "/student/assignments/a1");
    expect(screen.getByText("(required to unlock the next lesson)")).toBeInTheDocument();
    expect(screen.getByText(/Attempts 1 \/ 3 · Pass mark 60% · Score 8 \/ 10 · Passed/)).toBeInTheDocument();
    expect(screen.getByText(/Due /)).toBeInTheDocument();
  });

  it("marks the lesson as completed and reloads it", async () => {
    const user = userEvent.setup();
    mockLesson();
    vi.mocked(studentApi.completeLesson).mockResolvedValue({
      lessonId: "l1",
      status: "completed",
      openedAt: null,
      completedAt: null,
    });
    renderPage(<StudentLessonPage />, options);

    await user.click(await screen.findByRole("button", { name: "Mark lesson as completed" }));

    expect(studentApi.completeLesson).toHaveBeenCalledWith("l1");
    await waitFor(() => expect(studentApi.getLesson).toHaveBeenCalledTimes(2));
  });

  it("shows the reason when completing fails", async () => {
    const user = userEvent.setup();
    mockLesson();
    vi.mocked(studentApi.completeLesson).mockRejectedValue(new ApiError(409, "Pass the quiz first"));
    renderPage(<StudentLessonPage />, options);

    await user.click(await screen.findByRole("button", { name: "Mark lesson as completed" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Pass the quiz first");
  });

  it("shows a generic message when completing fails unexpectedly", async () => {
    const user = userEvent.setup();
    mockLesson();
    vi.mocked(studentApi.completeLesson).mockRejectedValue(new Error("offline"));
    renderPage(<StudentLessonPage />, options);

    await user.click(await screen.findByRole("button", { name: "Mark lesson as completed" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });

  it("shows a completed lesson without the button", async () => {
    mockLesson({ lesson: lesson({ progressStatus: "completed" }) });

    renderPage(<StudentLessonPage />, options);

    expect(await screen.findByText(/You have completed this lesson\./)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Mark lesson as completed" })).not.toBeInTheDocument();
  });

  it("explains why a locked lesson cannot be opened", async () => {
    vi.mocked(studentApi.getLesson).mockRejectedValue(new ApiError(423, "Locked", "previous_lesson_incomplete"));
    vi.mocked(studentApi.listLessonAssignments).mockRejectedValue(new ApiError(423, "Locked"));

    renderPage(<StudentLessonPage />, options);

    expect(await screen.findByRole("heading", { name: "Lesson unavailable" })).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Complete the previous lesson first");
    expect(screen.getByRole("link", { name: "← My courses" })).toHaveAttribute("href", "/student");
  });

  it("shows the plain error when there is no lock reason", async () => {
    vi.mocked(studentApi.getLesson).mockRejectedValue(new ApiError(404, "Lesson not found"));
    vi.mocked(studentApi.listLessonAssignments).mockRejectedValue(new ApiError(404, "Lesson not found"));

    renderPage(<StudentLessonPage />, options);

    expect(await screen.findByRole("alert")).toHaveTextContent("Lesson not found");
  });
});

describe("StudentAssignmentPage", () => {
  const options = { url: "/student/assignments/a1", path: "/student/assignments/:assignmentId" };

  it("shows the assignment details and lets the student start an attempt", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.getAssignment).mockResolvedValue(studentAssignment());
    vi.mocked(studentApi.listAttempts).mockResolvedValue([]);
    vi.mocked(studentApi.startAttempt).mockResolvedValue(attempt());
    renderPage(<StudentAssignmentPage />, options);

    expect(await screen.findByRole("heading", { level: 1, name: "Quiz 1" })).toBeInTheDocument();
    expect(screen.getByText("Answer all questions.")).toBeInTheDocument();
    expect(screen.getByText(/Attempts 0 \/ 3 · 10 points · Pass mark 60%/)).toBeInTheDocument();
    expect(screen.getByText("3 attempts left")).toBeInTheDocument();

    await user.click(await screen.findByRole("button", { name: "Start attempt 1" }));

    expect(await screen.findByRole("heading", { name: "Attempt 1" })).toBeInTheDocument();
    expect(screen.getByText(/How do you say hello/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "← Back to lesson" })).toHaveAttribute("href", "/student/lessons/l1");
  });

  it("continues an attempt that is already open", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.getAssignment).mockResolvedValue(studentAssignment({ attemptsUsed: 1 }));
    vi.mocked(studentApi.listAttempts).mockResolvedValue([attempt({ attemptNumber: 1 })]);
    vi.mocked(studentApi.startAttempt).mockResolvedValue(attempt({ attemptNumber: 1 }));
    renderPage(<StudentAssignmentPage />, options);

    await user.click(await screen.findByRole("button", { name: "Continue attempt 1" }));

    expect(await screen.findByRole("heading", { name: "Attempt 1" })).toBeInTheDocument();
  });

  it("shows a message when the attempt cannot be started", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.getAssignment).mockResolvedValue(studentAssignment());
    vi.mocked(studentApi.listAttempts).mockResolvedValue([]);
    vi.mocked(studentApi.startAttempt).mockRejectedValue(new ApiError(409, "Due date passed"));
    renderPage(<StudentAssignmentPage />, options);

    await user.click(await screen.findByRole("button", { name: "Start attempt 1" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Due date passed");
  });

  it("shows a generic message when starting fails unexpectedly", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.getAssignment).mockResolvedValue(studentAssignment());
    vi.mocked(studentApi.listAttempts).mockResolvedValue([]);
    vi.mocked(studentApi.startAttempt).mockRejectedValue(new Error("offline"));
    renderPage(<StudentAssignmentPage />, options);

    await user.click(await screen.findByRole("button", { name: "Start attempt 1" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });

  it.each([
    ["the due date has passed", studentAssignment({ dueAt: "2020-01-01T00:00:00Z" }), "The due date for this assignment has passed."],
    ["all attempts are used", studentAssignment({ attemptsUsed: 3 }), "You have used all 3 attempts."],
    ["there are no questions", studentAssignment({ questions: [] }), "This assignment has no questions yet."],
  ])("explains why nothing can be started when %s", async (_name, assignment, message) => {
    vi.mocked(studentApi.getAssignment).mockResolvedValue(assignment);
    vi.mocked(studentApi.listAttempts).mockResolvedValue([]);

    renderPage(<StudentAssignmentPage />, options);

    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Start attempt/ })).not.toBeInTheDocument();
  });

  it("uses the singular when one attempt is left", async () => {
    vi.mocked(studentApi.getAssignment).mockResolvedValue(studentAssignment({ attemptsUsed: 2 }));
    vi.mocked(studentApi.listAttempts).mockResolvedValue([]);

    renderPage(<StudentAssignmentPage />, options);

    expect(await screen.findByText("1 attempt left")).toBeInTheDocument();
  });

  it("shows finished attempts as results, newest first, and the pass badge", async () => {
    vi.mocked(studentApi.getAssignment).mockResolvedValue(
      studentAssignment({ attemptsUsed: 2, score: 9, passed: true, questions: [question()] }),
    );
    vi.mocked(studentApi.listAttempts).mockResolvedValue([
      attempt({ id: "t1", attemptNumber: 1, status: "graded", score: 4, maxScore: 10 }),
      attempt({ id: "t2", attemptNumber: 2, status: "graded", score: 9, maxScore: 10 }),
    ]);

    renderPage(<StudentAssignmentPage />, options);

    expect(await screen.findByRole("heading", { name: "Results" })).toBeInTheDocument();
    const headings = screen.getAllByRole("heading", { level: 3 }).map((h) => h.textContent);
    expect(headings[0]).toContain("Attempt 2");
    expect(headings[1]).toContain("Attempt 1");
    expect(screen.getByText("Passed")).toBeInTheDocument();
    expect(screen.getByText(/Your result 9 \/ 10/)).toBeInTheDocument();
  });

  it("shows the error when the assignment cannot be loaded", async () => {
    vi.mocked(studentApi.getAssignment).mockRejectedValue(new ApiError(403, "Not allowed"));
    vi.mocked(studentApi.listAttempts).mockRejectedValue(new ApiError(403, "Not allowed"));

    renderPage(<StudentAssignmentPage />, options);

    expect(await screen.findByRole("heading", { name: "Assignment unavailable" })).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Not allowed");
  });

  it("shows an error when the attempts cannot be loaded", async () => {
    vi.mocked(studentApi.getAssignment).mockResolvedValue(studentAssignment());
    vi.mocked(studentApi.listAttempts).mockRejectedValue(new ApiError(500, "Attempts unavailable"));

    renderPage(<StudentAssignmentPage />, options);

    expect(await screen.findByText("Attempts unavailable")).toBeInTheDocument();
  });
});
