import { useState } from "react";
import { adminApi } from "../api/admin";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

const roleOptions = [
  { value: "", label: "All roles" },
  { value: "admin", label: "Admin" },
  { value: "teacher", label: "Teacher" },
  { value: "student", label: "Student" },
];

export function AdminUsersPage() {
  const [role, setRole] = useState("");
  const { data: users, error, loading } = useFetch(() => adminApi.listUsers(role || undefined), [role]);

  return (
    <section>
      <h1>Users</h1>
      <div className="form-field filter-field">
        <label htmlFor="role-filter">Filter by role</label>
        <select id="role-filter" value={role} onChange={(event) => setRole(event.target.value)}>
          {roleOptions.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      {loading && <LoadingState label="Loading users…" />}
      {error && <ErrorState message={error} />}
      {!loading && !error && (!users || users.length === 0) && <EmptyState>No users match this filter.</EmptyState>}

      {!loading && !error && users && users.length > 0 && (
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Email</th>
                <th scope="col">Full name</th>
                <th scope="col">Role</th>
                <th scope="col">Status</th>
                <th scope="col">Locale</th>
              </tr>
            </thead>
            <tbody>
              {users.map((user) => (
                <tr key={user.id}>
                  <td>{user.email}</td>
                  <td>{user.fullName}</td>
                  <td>{user.role}</td>
                  <td>{user.status}</td>
                  <td>{user.locale}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
