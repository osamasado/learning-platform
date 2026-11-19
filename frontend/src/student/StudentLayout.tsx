import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { useDocumentLocale } from "../i18n/useDocumentLocale";
import { useTheme } from "../theme/useTheme";

export function StudentLayout() {
  const { user, logout } = useAuth();
  useDocumentLocale(user?.locale);
  const { theme, toggle } = useTheme();

  return (
    <div className="site">
      <header className="site-header">
        <div className="site-header__inner">
          <NavLink to="/student" className="brand">
            Learning Platform — Student
          </NavLink>
          <nav aria-label="Student navigation">
            <ul className="nav-list">
              <li>
                <NavLink
                  to="/student"
                  end
                  className={({ isActive }) => (isActive ? "nav-link nav-link--active" : "nav-link")}
                >
                  My courses
                </NavLink>
              </li>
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
