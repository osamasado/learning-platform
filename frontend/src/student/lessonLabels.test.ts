import { describe, expect, it } from "vitest";
import { assignmentStatusLabel, lockReasonLabel, progressLabel } from "./lessonLabels";

describe("lockReasonLabel", () => {
  it.each([
    ["previous_lesson_incomplete", "Complete the previous lesson first"],
    ["required_assignment_not_passed", "Pass the required assignment of the previous lesson"],
    ["not_started", "Not open yet"],
    ["no_start_time", "Not scheduled yet"],
    ["cancelled", "Cancelled"],
    ["something_new", "Locked"],
    [null, "Locked"],
  ])("maps %s", (reason, label) => {
    expect(lockReasonLabel(reason)).toBe(label);
  });
});

describe("progressLabel", () => {
  it("names each progress status", () => {
    expect(progressLabel("completed")).toBe("Completed");
    expect(progressLabel("in_progress")).toBe("In progress");
    expect(progressLabel("anything else")).toBe("Not started");
  });
});

describe("assignmentStatusLabel", () => {
  it("distinguishes passed and failed graded work", () => {
    expect(assignmentStatusLabel("graded", true)).toBe("Passed");
    expect(assignmentStatusLabel("graded", false)).toBe("Not passed");
  });

  it("names the other statuses", () => {
    expect(assignmentStatusLabel("submitted", false)).toBe("Waiting for grading");
    expect(assignmentStatusLabel("in_progress", false)).toBe("In progress");
    expect(assignmentStatusLabel("not_started", false)).toBe("Not started");
  });
});
