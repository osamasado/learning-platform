import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { useDocumentLocale } from "../i18n/useDocumentLocale";
import { useTheme } from "../theme/useTheme";

const navItems = [
  { to: "/teacher", label: "Dashboard" },
  { to: "/teacher/calendar", label: "Calendar" },
];

export function TeacherLayout() {
  const { user, logout } = useAuth();
  useDocumentLocale(user?.locale);
  const { theme, toggle } = useTheme();

  return (
    <div className="site">
      <header className="site-header">
        <div className="site-header__inner">
          <NavLink to="/teacher" className="brand">
            Learning Platform — Teacher
          </NavLink>
          <nav aria-label="Teacher navigation">
            <ul className="nav-list">
              {navItems.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    className={({ isActive }) => (isActive ? "nav-link nav-link--active" : "nav-link")}
                    end={item.to === "/teacher"}
                  >
                    {item.label}
                  </NavLink>
                </li>
              ))}
            </ul>
          </nav>
          <div className="admin-header-actions">
            <button type="button" className="button button--secondary" onClick={toggle}>
              {theme === "dark" ? "Light mode" : "Dark mode"}
            </button>
            <span>{user?.email}</span>
            <button type="button" className="button button--secondary" onClick={logout}>
              Log out
            </button>
          </div>
        </div>
      </header>
      <main className="site-main">
        <Outlet />
      </main>
    </div>
  );
}
