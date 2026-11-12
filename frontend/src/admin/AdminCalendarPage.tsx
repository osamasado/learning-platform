import { useState } from "react";
import { adminApi } from "../api/admin";
import { useFetch } from "../api/useFetch";
import { LessonCalendar } from "../components/LessonCalendar";

export function AdminCalendarPage() {
  const { data: courses } = useFetch(() => adminApi.listCourses(), []);
  const [courseId, setCourseId] = useState("");

  return (
    <section>
      <h1>Lesson calendar</h1>
      <div className="form-field filter-field">
        <label htmlFor="calendar-course-filter">Filter by course</label>
        <select id="calendar-course-filter" value={courseId} onChange={(event) => setCourseId(event.target.value)}>
          <option value="">All courses</option>
          {(courses ?? []).map((course) => (
            <option key={course.id} value={course.id}>
              {course.slug}
            </option>
          ))}
        </select>
      </div>
      <LessonCalendar
        fetchRange={(from, to) => adminApi.listCalendarLessons(from, to, courseId || undefined)}
        refetchKey={courseId}
        showCourse
      />
    </section>
  );
}
