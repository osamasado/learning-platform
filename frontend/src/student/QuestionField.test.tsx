import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { answer, question } from "../test/studentFixtures";
import { QuestionField, type Draft } from "./QuestionField";

function setup(props: Partial<Parameters<typeof QuestionField>[0]> = {}) {
  const handlers = {
    onChange: vi.fn(),
    onUpload: vi.fn(),
    onRemoveFile: vi.fn(),
    onOpenFile: vi.fn(),
  };
  const draft: Draft = { selected: [], text: "" };
  render(
    <QuestionField question={question()} number={1} draft={draft} saved={undefined} disabled={false} {...handlers} {...props} />,
  );
  return handlers;
}

describe("QuestionField", () => {
  it("shows the number, prompt and points in the legend", () => {
    setup();

    expect(screen.getByRole("group", { name: /1\. How do you say hello\?.*\(2 points\)/ })).toBeInTheDocument();
  });

  it("uses the singular for one point", () => {
    setup({ question: question({ points: 1 }) });

    expect(screen.getByText("(1 point)")).toBeInTheDocument();
  });

  it("selects a single choice with radio buttons", async () => {
    const user = userEvent.setup();
    const { onChange } = setup();

    await user.click(screen.getByRole("radio", { name: "Hallo" }));

    expect(onChange).toHaveBeenCalledWith({ selected: ["o1"], text: "" });
  });

  it("renders true/false questions as radio buttons too", () => {
    setup({ question: question({ questionType: "true_false" }) });

    expect(screen.getAllByRole("radio")).toHaveLength(2);
  });

  it("adds and removes options of a multiple-choice question", async () => {
    const user = userEvent.setup();
    const { onChange } = setup({
      question: question({ questionType: "multiple_choice" }),
      draft: { selected: ["o1"], text: "" },
    });
    expect(screen.getByText("Select all that apply.")).toBeInTheDocument();
    expect(screen.getByRole("checkbox", { name: "Hallo" })).toBeChecked();

    await user.click(screen.getByRole("checkbox", { name: "Tschüss" }));
    expect(onChange).toHaveBeenLastCalledWith({ selected: ["o1", "o2"], text: "" });

    await user.click(screen.getByRole("checkbox", { name: "Hallo" }));
    expect(onChange).toHaveBeenLastCalledWith({ selected: [], text: "" });
  });

  it("disables every option while busy", () => {
    setup({ disabled: true });

    expect(screen.getByRole("group")).toBeDisabled();
  });

  it("reports typed text for a short-answer question", () => {
    const { onChange } = setup({ question: question({ questionType: "short_text", options: [] }) });

    fireEvent.change(screen.getByRole("textbox"), { target: { value: "Guten Tag" } });

    expect(onChange).toHaveBeenCalledWith({ selected: [], text: "Guten Tag" });
  });

  describe("file questions", () => {
    const fileQuestion = question({ questionType: "file_upload", options: [] });

    it("asks for a file and says what is accepted", () => {
      setup({ question: fileQuestion });

      expect(screen.getByText("No file uploaded yet.")).toBeInTheDocument();
      expect(screen.getByText(/PDF, PNG or JPG/)).toBeInTheDocument();
      expect(screen.getByLabelText(/How do you say hello/)).toHaveAttribute("accept", ".pdf,.png,.jpg,.jpeg");
    });

    it("accepts audio files for audio questions", () => {
      setup({ question: question({ questionType: "audio_upload", options: [] }) });

      expect(screen.getByLabelText(/How do you say hello/)).toHaveAttribute("accept", ".mp3,.wav,.ogg");
    });

    it("uploads the chosen file immediately", async () => {
      const user = userEvent.setup();
      const { onUpload } = setup({ question: fileQuestion });
      const file = new File(["x"], "answer.pdf", { type: "application/pdf" });

      await user.upload(screen.getByLabelText(/How do you say hello/), file);

      expect(onUpload).toHaveBeenCalledWith(file);
    });

    it("shows the uploaded file with open and remove actions", async () => {
      const user = userEvent.setup();
      const { onOpenFile, onRemoveFile } = setup({
        question: fileQuestion,
        saved: answer({ fileName: "answer.pdf", mediaAssetId: "m1" }),
      });
      expect(screen.getByText("answer.pdf")).toBeInTheDocument();

      await user.click(screen.getByRole("button", { name: "Open" }));
      await user.click(screen.getByRole("button", { name: "Remove" }));

      expect(onOpenFile).toHaveBeenCalledWith("m1");
      expect(onRemoveFile).toHaveBeenCalledTimes(1);
    });

    it("hides upload and remove while busy", () => {
      setup({ question: fileQuestion, saved: answer({ fileName: "answer.pdf", mediaAssetId: "m1" }), disabled: true });

      expect(screen.queryByRole("button", { name: "Remove" })).not.toBeInTheDocument();
      expect(screen.queryByLabelText(/How do you say hello/)).not.toBeInTheDocument();
    });
  });
});
