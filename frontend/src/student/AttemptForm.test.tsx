import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { studentApi } from "../api/student";
import { answer, attempt, question } from "../test/studentFixtures";
import { AttemptForm } from "./AttemptForm";

vi.mock("../api/student", () => ({
  studentApi: {
    saveAnswers: vi.fn(),
    submitAttempt: vi.fn(),
    uploadAnswerFile: vi.fn(),
    removeAnswerFile: vi.fn(),
  },
}));

const questions = [
  question(),
  question({ id: "q2", questionType: "short_text", prompt: "Say hello in German", options: [] }),
  question({ id: "q3", questionType: "file_upload", prompt: "Upload your notes", options: [] }),
];

function setup(initial = attempt()) {
  const onSubmitted = vi.fn();
  const onOpenFile = vi.fn();
  render(<AttemptForm initial={initial} questions={questions} onSubmitted={onSubmitted} onOpenFile={onOpenFile} />);
  return { onSubmitted, onOpenFile };
}

beforeEach(() => {
  vi.mocked(studentApi.saveAnswers).mockReset().mockResolvedValue(attempt());
  vi.mocked(studentApi.submitAttempt).mockReset().mockResolvedValue(attempt({ status: "submitted" }));
  vi.mocked(studentApi.uploadAnswerFile).mockReset();
  vi.mocked(studentApi.removeAnswerFile).mockReset();
});

describe("AttemptForm", () => {
  it("shows the attempt number and every question", () => {
    setup(attempt({ attemptNumber: 2 }));

    expect(screen.getByRole("heading", { name: "Attempt 2" })).toBeInTheDocument();
    expect(screen.getByText(/How do you say hello/)).toBeInTheDocument();
    expect(screen.getByText(/Say hello in German/)).toBeInTheDocument();
    expect(screen.getByText(/Upload your notes/)).toBeInTheDocument();
  });

  it("restores answers saved earlier", () => {
    setup(
      attempt({
        answers: [
          answer({ questionId: "q1", selectedOptionIds: ["o2"] }),
          answer({ questionId: "q2", textResponse: "Guten Tag" }),
        ],
      }),
    );

    expect(screen.getByRole("radio", { name: "Tschüss" })).toBeChecked();
    expect(screen.getByRole("textbox")).toHaveValue("Guten Tag");
  });

  it("saves choice and text answers but not file questions", async () => {
    const user = userEvent.setup();
    setup();
    await user.click(screen.getByRole("radio", { name: "Hallo" }));
    await user.type(screen.getByRole("textbox"), "Hi");

    await user.click(screen.getByRole("button", { name: "Save answers" }));

    expect(studentApi.saveAnswers).toHaveBeenCalledWith("t1", [
      { questionId: "q1", selectedOptionIds: ["o1"] },
      { questionId: "q2", textResponse: "Hi" },
    ]);
    expect(await screen.findByRole("status")).toHaveTextContent("Answers saved.");
  });

  it("shows an error when saving fails", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.saveAnswers).mockRejectedValue(new ApiError(409, "Attempt already submitted"));
    setup();

    await user.click(screen.getByRole("button", { name: "Save answers" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Attempt already submitted");
  });

  it("shows a generic error for unexpected failures", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.saveAnswers).mockRejectedValue(new Error("offline"));
    setup();

    await user.click(screen.getByRole("button", { name: "Save answers" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });

  it("asks for confirmation before submitting and lets the student keep working", async () => {
    const user = userEvent.setup();
    setup();

    await user.click(screen.getByRole("button", { name: "Submit attempt" }));
    expect(screen.getByRole("alertdialog")).toHaveTextContent("You cannot change your answers after submitting");
    expect(studentApi.submitAttempt).not.toHaveBeenCalled();

    await user.click(screen.getByRole("button", { name: "Keep working" }));
    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  });

  it("saves, submits and reports the submission once confirmed", async () => {
    const user = userEvent.setup();
    const { onSubmitted } = setup();
    await user.click(screen.getByRole("radio", { name: "Hallo" }));

    await user.click(screen.getByRole("button", { name: "Submit attempt" }));
    await user.click(screen.getByRole("button", { name: "Yes, submit" }));

    await waitFor(() => expect(onSubmitted).toHaveBeenCalledTimes(1));
    expect(studentApi.saveAnswers).toHaveBeenCalledWith("t1", expect.arrayContaining([{ questionId: "q1", selectedOptionIds: ["o1"] }]));
    expect(studentApi.submitAttempt).toHaveBeenCalledWith("t1");
  });

  it("does not report a submission that failed", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.submitAttempt).mockRejectedValue(new ApiError(409, "Already submitted"));
    const { onSubmitted } = setup();

    await user.click(screen.getByRole("button", { name: "Submit attempt" }));
    await user.click(screen.getByRole("button", { name: "Yes, submit" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Already submitted");
    expect(onSubmitted).not.toHaveBeenCalled();
  });

  it("uploads a file answer and shows it", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.uploadAnswerFile).mockResolvedValue(
      attempt({ answers: [answer({ questionId: "q3", fileName: "notes.pdf", mediaAssetId: "m1" })] }),
    );
    setup();
    const file = new File(["x"], "notes.pdf", { type: "application/pdf" });

    await user.upload(screen.getByLabelText(/Upload your notes/), file);

    expect(studentApi.uploadAnswerFile).toHaveBeenCalledWith("t1", "q3", file);
    expect(await screen.findByText("notes.pdf")).toBeInTheDocument();
  });

  it("removes an uploaded file and opens it on request", async () => {
    const user = userEvent.setup();
    vi.mocked(studentApi.removeAnswerFile).mockResolvedValue(attempt());
    const { onOpenFile } = setup(
      attempt({ answers: [answer({ questionId: "q3", fileName: "notes.pdf", mediaAssetId: "m1" })] }),
    );

    await user.click(screen.getByRole("button", { name: "Open" }));
    expect(onOpenFile).toHaveBeenCalledWith("m1");

    await user.click(screen.getByRole("button", { name: "Remove" }));

    expect(studentApi.removeAnswerFile).toHaveBeenCalledWith("t1", "q3");
    expect(await screen.findByText("No file uploaded yet.")).toBeInTheDocument();
  });
});
