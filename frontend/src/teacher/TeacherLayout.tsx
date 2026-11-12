import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { useTheme } from "../theme/useTheme";

export function TeacherLayout() {
  const { user, logout } = useAuth();
  const { theme, toggle } = useTheme();

  return (
    <div className="site">
      <header className="site-header">
        <div className="site-header__inner">
          <NavLink to="/teacher" className="brand">
            Learning Platform — Teacher
          </NavLink>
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
