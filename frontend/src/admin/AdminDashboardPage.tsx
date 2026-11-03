import { Link } from "react-router-dom";
import { adminApi } from "../api/admin";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";

export function AdminDashboardPage() {
  const { data, error, loading } = useFetch(
    async () => {
      const [users, courses, enrollments] = await Promise.all([
        adminApi.listUsers(),
        adminApi.listCourses(),
        adminApi.listEnrollments(),
      ]);
      return { users, courses, enrollments };
    },
    [],
  );

  if (loading) return <LoadingState label="Loading overview…" />;
  if (error) return <ErrorState message={error} />;

  return (
    <section>
      <h1>Admin dashboard</h1>
      <dl className="stat-grid">
        <div className="stat-card">
          <dt>
            <Link to="/admin/users">Users</Link>
          </dt>
          <dd>{data?.users.length ?? 0}</dd>
        </div>
        <div className="stat-card">
          <dt>
            <Link to="/admin/courses">Courses</Link>
          </dt>
          <dd>{data?.courses.length ?? 0}</dd>
        </div>
        <div className="stat-card">
          <dt>
            <Link to="/admin/enrollments">Enrollments</Link>
          </dt>
          <dd>{data?.enrollments.length ?? 0}</dd>
        </div>
      </dl>
    </section>
  );
}
