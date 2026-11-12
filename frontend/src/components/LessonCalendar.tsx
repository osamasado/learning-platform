import { useMemo, useState } from "react";
import { useFetch } from "../api/useFetch";
import type { CalendarLesson } from "../api/types";
import { addDays, addMonths, dayKey, monthGrid, startOfMonth } from "../calendar/dateRange";
import { EmptyState, ErrorState, LoadingState } from "./RequestState";

interface LessonCalendarProps {
  /** Loads lessons in [from, to) as ISO instants. */
  fetchRange: (from: string, to: string) => Promise<CalendarLesson[]>;
  /** Changing this (e.g. a course filter) triggers a reload. */
  refetchKey?: string;
  showCourse?: boolean;
}

const statusLabels: Record<string, string> = {
  draft: "Draft",
  cancelled: "Cancelled",
  completed: "Completed",
};

export function LessonCalendar({ fetchRange, refetchKey = "", showCourse = false }: LessonCalendarProps) {
  const [monthStart, setMonthStart] = useState(() => startOfMonth(new Date()));
  const grid = useMemo(() => monthGrid(monthStart), [monthStart]);

  const {
    data: lessons,
    error,
    loading,
  } = useFetch(() => fetchRange(grid.start.toISOString(), grid.end.toISOString()), [
    grid.start.getTime(),
    refetchKey,
  ]);

  const lessonsByDay = useMemo(() => {
    const byDay = new Map<string, CalendarLesson[]>();
    for (const lesson of lessons ?? []) {
      const key = dayKey(new Date(lesson.startsAt));
      byDay.set(key, [...(byDay.get(key) ?? []), lesson]);
    }
    return byDay;
  }, [lessons]);

  const monthLabel = monthStart.toLocaleDateString(undefined, { month: "long", year: "numeric" });
  const weekdayLabels = Array.from({ length: 7 }, (_, index) =>
    addDays(grid.start, index).toLocaleDateString(undefined, { weekday: "short" }),
  );
  const [todayKey] = useState(() => dayKey(new Date()));

  return (
    <div className="calendar">
      <div className="calendar__toolbar">
        <button
          type="button"
          className="button button--secondary"
          onClick={() => setMonthStart(addMonths(monthStart, -1))}
        >
          Previous month
        </button>
        <button
          type="button"
          className="button button--secondary"
          onClick={() => setMonthStart(startOfMonth(new Date()))}
        >
          Today
        </button>
        <button
          type="button"
          className="button button--secondary"
          onClick={() => setMonthStart(addMonths(monthStart, 1))}
        >
          Next month
        </button>
        <h2 className="calendar__title" aria-live="polite">
          {monthLabel}
        </h2>
      </div>

      {loading && <LoadingState label="Loading lessons…" />}
      {error && <ErrorState message={error} />}
      {!loading && !error && lessons?.length === 0 && <EmptyState>No lessons are scheduled this month.</EmptyState>}

      {!error && (
        <div className="calendar__scroll">
          <table className="calendar__grid">
            <caption className="visually-hidden">Lessons in {monthLabel}</caption>
            <thead>
              <tr>
                {weekdayLabels.map((label) => (
                  <th key={label} scope="col">
                    {label}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {Array.from({ length: grid.weeks }, (_, week) => (
                <tr key={week}>
                  {Array.from({ length: 7 }, (_, weekday) => {
                    const date = addDays(grid.start, week * 7 + weekday);
                    const key = dayKey(date);
                    const inMonth = date.getMonth() === monthStart.getMonth();
                    const dayLessons = lessonsByDay.get(key) ?? [];
                    return (
                      <td
                        key={key}
                        className={inMonth ? "calendar__day" : "calendar__day calendar__day--outside"}
                        aria-current={key === todayKey ? "date" : undefined}
                      >
                        <time dateTime={key} className="calendar__date">
                          {date.getDate()}
                        </time>
                        {dayLessons.length > 0 && (
                          <ul className="calendar__lessons">
                            {dayLessons.map((lesson) => (
                              <li
                                key={lesson.id}
                                className={
                                  lesson.status === "cancelled"
                                    ? "calendar__lesson calendar__lesson--cancelled"
                                    : "calendar__lesson"
                                }
                              >
                                <span className="calendar__time">
                                  {new Date(lesson.startsAt).toLocaleTimeString(undefined, {
                                    hour: "2-digit",
                                    minute: "2-digit",
                                  })}
                                </span>{" "}
                                {lesson.title}
                                {showCourse && <span className="calendar__course"> · {lesson.courseSlug}</span>}
                                {statusLabels[lesson.status] && (
                                  <span className="calendar__status"> ({statusLabels[lesson.status]})</span>
                                )}
                              </li>
                            ))}
                          </ul>
                        )}
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
