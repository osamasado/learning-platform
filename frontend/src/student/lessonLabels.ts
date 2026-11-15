/** Human readable reason a lesson is locked (codes come from the backend StudentLessonDto). */
export function lockReasonLabel(reason: string | null): string {
  switch (reason) {
    case "previous_lesson_incomplete":
      return "Complete the previous lesson first";
    case "required_assignment_not_passed":
      return "Pass the required assignment of the previous lesson";
    case "not_started":
      return "Not open yet";
    case "no_start_time":
      return "Not scheduled yet";
    case "cancelled":
      return "Cancelled";
    default:
      return "Locked";
  }
}

export function progressLabel(status: string): string {
  if (status === "completed") return "Completed";
  if (status === "in_progress") return "In progress";
  return "Not started";
}

export function assignmentStatusLabel(status: string, passed: boolean): string {
  switch (status) {
    case "graded":
      return passed ? "Passed" : "Not passed";
    case "submitted":
      return "Waiting for grading";
    case "in_progress":
      return "In progress";
    default:
      return "Not started";
  }
}
