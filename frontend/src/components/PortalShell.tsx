import { LogOut, Moon, Sun } from "lucide-react";
import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { useDocumentLocale } from "../i18n/useDocumentLocale";
import { useTheme } from "../theme/useTheme";

export interface PortalNavItem {
  to: string;
  label: string;
  end?: boolean;
}

interface PortalShellProps {
  homePath: string;
  portalName: string;
  navLabel: string;
  items: PortalNavItem[];
}

/** Shared app shell for the signed-in student, teacher and admin areas. */
export function PortalShell({ homePath, portalName, navLabel, items }: PortalShellProps) {
  const { user, logout } = useAuth();
  const { isDark, toggle } = useTheme();
  useDocumentLocale(user?.locale);

  return (
    <div className="site">
      <a href="#main-content" className="skip-link">
        Skip to main content
      </a>
      <header className="portal-header">
        <div className="portal-header__inner">
          <NavLink to={homePath} className="brand portal-header__brand">
            Learning Platform
            <span className="portal-header__portal">{portalName}</span>
          </NavLink>

          <div className="portal-header__actions">
            {user && (
              <span className="portal-header__user" title={user.email}>
                {user.fullName}
              </span>
            )}
            <button
              type="button"
              className="icon-button"
              onClick={toggle}
              aria-label={isDark ? "Switch to light theme" : "Switch to dark theme"}
            >
              {isDark ? <Sun aria-hidden="true" size={20} /> : <Moon aria-hidden="true" size={20} />}
            </button>
            <button type="button" className="button button--secondary" onClick={logout}>
              <LogOut aria-hidden="true" size={18} className="icon-directional" />
              Log out
            </button>
          </div>

          <nav className="portal-nav" aria-label={navLabel}>
            <ul className="portal-nav__list">
              {items.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    end={item.end}
                    className={({ isActive }) =>
                      isActive ? "portal-nav__link portal-nav__link--active" : "portal-nav__link"
                    }
                  >
                    {item.label}
                  </NavLink>
                </li>
              ))}
            </ul>
          </nav>
        </div>
      </header>
      <main id="main-content" className="site-main" tabIndex={-1}>
        <Outlet />
      </main>
    </div>
  );
}
