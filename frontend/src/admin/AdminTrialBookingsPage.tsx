import { useMemo, useState } from "react";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { useFetch } from "../api/useFetch";
import { EmptyState, ErrorState, LoadingState } from "../components/RequestState";

const statuses = [
  { value: "new", label: "New" },
  { value: "contacted", label: "Contacted" },
  { value: "converted", label: "Converted" },
  { value: "cancelled", label: "Cancelled" },
];

export function AdminTrialBookingsPage() {
  const [reloadKey, setReloadKey] = useState(0);
  const { data: bookings, error, loading } = useFetch(() => adminApi.listTrialBookings(), [reloadKey]);
  const [status, setStatus] = useState("");
  const [notice, setNotice] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const filteredBookings = useMemo(
    () => (bookings ?? []).filter((booking) => !status || booking.status === status),
    [bookings, status],
  );

  async function changeStatus(id: string, name: string, next: string) {
    try {
      await adminApi.updateTrialBookingStatus(id, next);
      setActionError(null);
      setNotice(`Marked the request from ${name} as ${next}.`);
      setReloadKey((key) => key + 1);
    } catch (err) {
      setNotice(null);
      setActionError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  return (
    <section>
      <h1>Trial requests</h1>
      <div className="form-field filter-field">
        <label htmlFor="trial-status-filter">Filter by status</label>
        <select id="trial-status-filter" value={status} onChange={(event) => setStatus(event.target.value)}>
          <option value="">All statuses</option>
          {statuses.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      {notice && (
        <p role="status" className="success-state">
          {notice}
        </p>
      )}
      {actionError && <ErrorState message={actionError} />}
      {loading && <LoadingState label="Loading trial requests…" />}
      {error && <ErrorState message={error} />}
      {!loading && !error && filteredBookings.length === 0 && (
        <EmptyState>No trial requests match this filter.</EmptyState>
      )}

      {!loading && !error && filteredBookings.length > 0 && (
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Received</th>
                <th scope="col">Name</th>
                <th scope="col">Email</th>
                <th scope="col">Course</th>
                <th scope="col">Message</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {filteredBookings.map((booking) => (
                <tr key={booking.id}>
                  <td>{new Date(booking.createdAt).toLocaleString()}</td>
                  <td>{booking.fullName}</td>
                  <td>
                    <a href={`mailto:${booking.email}`}>{booking.email}</a>
                  </td>
                  <td>{booking.courseSlug}</td>
                  <td>{booking.message || "—"}</td>
                  <td>
                    <select
                      aria-label={`Status of the request from ${booking.fullName}`}
                      value={booking.status}
                      onChange={(event) => void changeStatus(booking.id, booking.fullName, event.target.value)}
                    >
                      {statuses.map((option) => (
                        <option key={option.value} value={option.value}>
                          {option.label}
                        </option>
                      ))}
                    </select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
