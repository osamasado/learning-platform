import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { answer, attempt, question } from "../test/studentFixtures";
import { AttemptResult } from "./AttemptResult";

const questions = [
  question(),
  question({ id: "q2", questionType: "short_text", prompt: "Say hello", options: [] }),
  question({ id: "q3", questionType: "file_upload", prompt: "Upload", options: [] }),
  question({ id: "q4", questionType: "short_text", prompt: "Unanswered", options: [] }),
];

function setup(a = attempt()) {
  const onOpenFile = vi.fn();
  render(<AttemptResult attempt={a} questions={questions} onOpenFile={onOpenFile} />);
  return { onOpenFile };
}

describe("AttemptResult", () => {
  it("explains that grading is still pending and shows no scores", () => {
    setup(
      attempt({
        status: "submitted",
        submittedAt: "2026-11-20T10:30:00Z",
        answers: [answer({ questionId: "q1", selectedOptionIds: ["o1"], score: 2, correct: true })],
      }),
    );

    expect(screen.getByText("Waiting for grading")).toBeInTheDocument();
    expect(screen.getByText(/A teacher still has to grade your answers/)).toBeInTheDocument();
    expect(screen.getByText(/Submitted/)).toBeInTheDocument();
    expect(screen.queryByText(/Score/)).not.toBeInTheDocument();
    expect(screen.queryByText("Correct")).not.toBeInTheDocument();
  });

  it("shows the score, teacher feedback and per-question results once graded", () => {
    setup(
      attempt({
        status: "graded",
        score: 3,
        maxScore: 6,
        feedback: "Good effort",
        answers: [
          answer({ questionId: "q1", selectedOptionIds: ["o1"], score: 2, correct: true }),
          answer({ questionId: "q2", textResponse: "Hi", score: 0, correct: false, feedback: "Be more formal" }),
        ],
      }),
    );

    expect(screen.getByText("Graded")).toBeInTheDocument();
    expect(screen.getByText("Score 3 / 6")).toBeInTheDocument();
    expect(screen.getByText(/Good effort/)).toBeInTheDocument();
    expect(screen.getByText("Correct")).toBeInTheDocument();
    expect(screen.getByText("Incorrect")).toBeInTheDocument();
    expect(screen.getByText("Be more formal")).toBeInTheDocument();
    expect(screen.getByText(/2 \/ 2 points/)).toBeInTheDocument();
  });

  it("shows what the student answered, in words", () => {
    setup(
      attempt({
        answers: [
          answer({ questionId: "q1", selectedOptionIds: ["o1", "o2"] }),
          answer({ questionId: "q2", textResponse: "Guten Tag" }),
        ],
      }),
    );

    expect(screen.getByText(/Your answer:\s*Hallo, Tschüss/)).toBeInTheDocument();
    expect(screen.getByText(/Your answer:\s*Guten Tag/)).toBeInTheDocument();
    expect(screen.getAllByText(/No answer/)).toHaveLength(2);
  });

  it("lets the student open an uploaded file", async () => {
    const user = userEvent.setup();
    const { onOpenFile } = setup(
      attempt({ answers: [answer({ questionId: "q3", fileName: "notes.pdf", mediaAssetId: "m1" })] }),
    );

    await user.click(screen.getByRole("button", { name: "Open notes.pdf" }));

    expect(onOpenFile).toHaveBeenCalledWith("m1");
  });
});
