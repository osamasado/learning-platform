import { EmptyState } from "../components/RequestState";

/**
 * Shell only (#39) - today's lessons, assigned courses, and pending grading are all backed by
 * Phase 4/5 data (lessons, assignments) that doesn't exist yet, and there's no teacher-facing
 * "my assigned courses" endpoint either (only the admin-facing assignment routes from #36). Each
 * section is a deliberate, correct empty state until that data and those endpoints exist.
 */
export function TeacherDashboardPage() {
  return (
    <section>
      <h1>Teacher dashboard</h1>

      <section className="dashboard-section">
        <h2>Today's lessons</h2>
        <EmptyState>Lesson scheduling is coming in Phase 4.</EmptyState>
      </section>

      <section className="dashboard-section">
        <h2>Assigned courses</h2>
        <EmptyState>Viewing your assigned courses here is coming once Phase 4 adds a teacher-facing endpoint for it.</EmptyState>
      </section>

      <section className="dashboard-section">
        <h2>Pending grading</h2>
        <EmptyState>Assignments and grading are coming in Phase 5.</EmptyState>
      </section>
    </section>
  );
}
