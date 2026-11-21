import { describe, expect, it } from "vitest";
import { addDays, addMonths, dayKey, monthGrid, startOfDay, startOfMonth } from "./dateRange";

describe("dateRange", () => {
  it("finds the first of the month and moves between months", () => {
    expect(startOfMonth(new Date(2026, 10, 20, 15, 30))).toEqual(new Date(2026, 10, 1));
    expect(addMonths(new Date(2026, 10, 20), 1)).toEqual(new Date(2026, 11, 1));
    expect(addMonths(new Date(2026, 0, 31), -1)).toEqual(new Date(2025, 11, 1));
  });

  it("truncates to local midnight and adds whole days across month ends", () => {
    expect(startOfDay(new Date(2026, 10, 20, 23, 59))).toEqual(new Date(2026, 10, 20));
    expect(addDays(new Date(2026, 10, 30), 1)).toEqual(new Date(2026, 11, 1));
  });

  it("builds a Monday-first grid of whole weeks", () => {
    // 1 November 2026 is a Sunday, so the grid starts on Monday 26 October and needs six rows.
    const grid = monthGrid(new Date(2026, 10, 1));
    expect(grid.start).toEqual(new Date(2026, 9, 26));
    expect(grid.weeks).toBe(6);
    expect(grid.end).toEqual(addDays(grid.start, 42));
  });

  it("uses five rows when the month fits", () => {
    // 1 September 2026 is a Tuesday and the month has 30 days: 1 + 30 days = 5 weeks.
    expect(monthGrid(new Date(2026, 8, 1)).weeks).toBe(5);
  });

  it("formats a local calendar-day key with zero padding", () => {
    expect(dayKey(new Date(2026, 0, 5))).toBe("2026-01-05");
    expect(dayKey(new Date(2026, 10, 20, 23, 59))).toBe("2026-11-20");
  });
});
