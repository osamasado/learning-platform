import { PortalShell } from "../components/PortalShell";

const items = [
  { to: "/teacher", label: "Dashboard", end: true },
  { to: "/teacher/calendar", label: "Calendar" },
];

export function TeacherLayout() {
  return <PortalShell homePath="/teacher" portalName="Teacher" navLabel="Teacher navigation" items={items} />;
}
