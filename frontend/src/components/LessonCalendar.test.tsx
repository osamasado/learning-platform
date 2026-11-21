import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { calendarLesson } from "../test/teacherFixtures";
import { LessonCalendar } from "./LessonCalendar";

/** The calendar formats month names in the browser's locale, so expectations do the same. */
function monthLabel(year: number, monthIndex: number) {
  return new Date(year, monthIndex, 1).toLocaleDateString(undefined, { month: "long", year: "numeric" });
}

beforeEach(() => {
  // Only the clock is faked, so promises and user-event keep working normally.
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(new Date(2026, 10, 15, 12, 0, 0));
});

afterEach(() => {
  vi.useRealTimers();
});

describe("LessonCalendar", () => {
  it("asks for the visible weeks and shows a month grid with today marked", async () => {
    const fetchRange = vi.fn().mockResolvedValue([]);

    render(<LessonCalendar fetchRange={fetchRange} />);

    expect(screen.getByRole("status")).toHaveTextContent("Loading lessons…");
    expect(await screen.findByText("No lessons are scheduled this month.")).toBeInTheDocument();
    // November 2026 starts on a Sunday: the grid runs Monday 26 Oct for six weeks.
    const [from, to] = fetchRange.mock.calls[0] as [string, string];
    expect(new Date(from)).toEqual(new Date(2026, 9, 26));
    expect(new Date(to)).toEqual(new Date(2026, 11, 7));
    expect(screen.getByRole("heading", { level: 2 })).toHaveTextContent(monthLabel(2026, 10));
    expect(document.querySelector('td[aria-current="date"]')).toHaveTextContent("15");
    expect(screen.getAllByRole("columnheader")).toHaveLength(7);
  });

  it("places lessons on their day with time, course and status", async () => {
    const fetchRange = vi.fn().mockResolvedValue([
      calendarLesson({ id: "a", title: "Greetings", startsAt: "2026-11-20T09:30:00" }),
      calendarLesson({ id: "b", title: "Numbers", startsAt: "2026-11-20T11:00:00", status: "cancelled" }),
      calendarLesson({ id: "c", title: "Verbs", startsAt: "2026-11-21T08:00:00", status: "draft" }),
    ]);

    render(<LessonCalendar fetchRange={fetchRange} showCourse />);

    const day20 = (await screen.findByText("Greetings")).closest("td") as HTMLElement;
    expect(within(day20).getByText("20")).toBeInTheDocument();
    expect(within(day20).getByText("Numbers")).toBeInTheDocument();
    expect(within(day20).getAllByText(/german-a1/)).toHaveLength(2);
    expect(within(day20).getByText("(Cancelled)")).toBeInTheDocument();
    expect(within(day20).getByText("Numbers").closest("li")).toHaveClass("calendar__lesson--cancelled");
    const day21 = screen.getByText("Verbs").closest("td") as HTMLElement;
    expect(within(day21).getByText("(Draft)")).toBeInTheDocument();
  });

  it("omits the course unless asked", async () => {
    render(<LessonCalendar fetchRange={vi.fn().mockResolvedValue([calendarLesson()])} />);

    await screen.findByText("Greetings");
    expect(screen.queryByText(/german-a1/)).not.toBeInTheDocument();
  });

  it("moves between months and back to today, reloading each time", async () => {
    const user = userEvent.setup();
    const fetchRange = vi.fn().mockResolvedValue([]);
    render(<LessonCalendar fetchRange={fetchRange} />);
    await screen.findByText("No lessons are scheduled this month.");

    await user.click(screen.getByRole("button", { name: "Next month" }));
    await waitFor(() => expect(screen.getByRole("heading", { level: 2 })).toHaveTextContent(monthLabel(2026, 11)));

    await user.click(screen.getByRole("button", { name: "Previous month" }));
    await user.click(screen.getByRole("button", { name: "Previous month" }));
    await waitFor(() => expect(screen.getByRole("heading", { level: 2 })).toHaveTextContent(monthLabel(2026, 9)));

    await user.click(screen.getByRole("button", { name: "Today" }));
    await waitFor(() => expect(screen.getByRole("heading", { level: 2 })).toHaveTextContent(monthLabel(2026, 10)));
    expect(fetchRange.mock.calls.length).toBeGreaterThanOrEqual(4);
  });

  it("reloads when the refetch key changes", async () => {
    const fetchRange = vi.fn().mockResolvedValue([]);
    const { rerender } = render(<LessonCalendar fetchRange={fetchRange} refetchKey="all" />);
    await screen.findByText("No lessons are scheduled this month.");

    rerender(<LessonCalendar fetchRange={fetchRange} refetchKey="c1" />);

    await waitFor(() => expect(fetchRange).toHaveBeenCalledTimes(2));
  });

  it("shows the error instead of the grid", async () => {
    render(<LessonCalendar fetchRange={vi.fn().mockRejectedValue(new ApiError(500, "Calendar unavailable"))} />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Calendar unavailable");
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
  });
});
