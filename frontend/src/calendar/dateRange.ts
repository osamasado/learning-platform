/**
 * Calendar boundaries are computed in the viewer's local timezone and sent to the API as absolute
 * instants; the backend treats them as a half-open interval [from, to).
 */

export interface MonthGrid {
  /** First day shown (a Monday, local midnight); may belong to the previous month. */
  start: Date;
  /** Exclusive end (local midnight after the last shown day). */
  end: Date;
  weeks: number;
}

export function startOfMonth(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), 1);
}

export function addMonths(date: Date, months: number): Date {
  return new Date(date.getFullYear(), date.getMonth() + months, 1);
}

export function startOfDay(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate());
}

export function addDays(date: Date, days: number): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + days);
}

/** Weeks start on Monday; the grid covers whole weeks so it never exceeds six rows (42 days). */
export function monthGrid(monthStart: Date): MonthGrid {
  const year = monthStart.getFullYear();
  const month = monthStart.getMonth();
  const offset = (monthStart.getDay() + 6) % 7;
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const weeks = Math.ceil((offset + daysInMonth) / 7);
  const start = new Date(year, month, 1 - offset);
  return { start, end: addDays(start, weeks * 7), weeks };
}

/** Local calendar-day key (YYYY-MM-DD), used to bucket lessons into grid cells. */
export function dayKey(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${date.getFullYear()}-${month}-${day}`;
}
