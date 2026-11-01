import { NavLink, Outlet } from "react-router-dom";

const currentYear = new Date().getFullYear();

const navItems = [
  { to: "/", label: "Home" },
  { to: "/courses", label: "Courses" },
  { to: "/articles", label: "News" },
  { to: "/trial", label: "Book a Trial" },
  { to: "/contact", label: "Contact" },
];

export function Layout() {
  return (
    <div className="site">
      <header className="site-header">
        <div className="site-header__inner">
          <NavLink to="/" className="brand">
            Learning Platform
          </NavLink>
          <nav aria-label="Main navigation">
            <ul className="nav-list">
              {navItems.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    className={({ isActive }) => (isActive ? "nav-link nav-link--active" : "nav-link")}
                    end={item.to === "/"}
                  >
                    {item.label}
                  </NavLink>
                </li>
              ))}
            </ul>
          </nav>
        </div>
      </header>
      <main className="site-main">
        <Outlet />
      </main>
      <footer className="site-footer">
        <p>&copy; {currentYear} Learning Platform. Demo build.</p>
      </footer>
    </div>
  );
}
