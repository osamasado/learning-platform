import { teacherApi } from "../api/teacher";
import { LessonCalendar } from "../components/LessonCalendar";

export function TeacherCalendarPage() {
  return (
    <section>
      <h1>Lesson calendar</h1>
      <LessonCalendar fetchRange={(from, to) => teacherApi.listCalendarLessons(from, to)} showCourse />
    </section>
  );
}
