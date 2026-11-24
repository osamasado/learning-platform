import { PortalShell } from "../components/PortalShell";

const items = [
  { to: "/admin", label: "Dashboard", end: true },
  { to: "/admin/users", label: "Users" },
  { to: "/admin/courses", label: "Courses" },
  { to: "/admin/articles", label: "Articles" },
  { to: "/admin/enrollments", label: "Enrollments" },
  { to: "/admin/trial-bookings", label: "Trial requests" },
  { to: "/admin/calendar", label: "Calendar" },
  { to: "/admin/settings", label: "Settings" },
];

export function AdminLayout() {
  return <PortalShell homePath="/admin" portalName="Admin" navLabel="Admin navigation" items={items} />;
}
