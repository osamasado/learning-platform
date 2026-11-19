import { NavLink, Outlet } from "react-router-dom";
import { LanguageSwitcher } from "../i18n/LanguageSwitcher";
import { useDocumentLocale } from "../i18n/useDocumentLocale";
import { useI18n } from "../i18n/useI18n";

const currentYear = new Date().getFullYear();

const navItems = [
  { to: "/", labelKey: "nav.home" },
  { to: "/courses", labelKey: "nav.courses" },
  { to: "/articles", labelKey: "nav.news" },
  { to: "/trial", labelKey: "nav.trial" },
  { to: "/contact", labelKey: "nav.contact" },
] as const;

export function Layout() {
  const { locale, t } = useI18n();

  useDocumentLocale(locale);

  return (
    <div className="site">
      <header className="site-header">
        <div className="site-header__inner">
          <NavLink to="/" className="brand">
            {t("brand")}
          </NavLink>
          <nav aria-label={t("nav.main")}>
            <ul className="nav-list">
              {navItems.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    className={({ isActive }) => (isActive ? "nav-link nav-link--active" : "nav-link")}
                    end={item.to === "/"}
                  >
                    {t(item.labelKey)}
                  </NavLink>
                </li>
              ))}
            </ul>
          </nav>
          <LanguageSwitcher />
        </div>
      </header>
      <main className="site-main">
        <Outlet />
      </main>
      <footer className="site-footer">
        <p>{t("footer.text", { year: currentYear })}</p>
      </footer>
    </div>
  );
}
