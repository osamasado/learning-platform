import { PortalShell } from "../components/PortalShell";

const items = [{ to: "/student", label: "My courses", end: true }];

export function StudentLayout() {
  return <PortalShell homePath="/student" portalName="Student" navLabel="Student navigation" items={items} />;
}
