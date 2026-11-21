import { Menu, Moon, Sun, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { Link, NavLink, Outlet } from "react-router-dom";
import { LanguageSwitcher } from "../i18n/LanguageSwitcher";
import { useDocumentLocale } from "../i18n/useDocumentLocale";
import { useI18n } from "../i18n/useI18n";
import { useTheme } from "../theme/useTheme";

const currentYear = new Date().getFullYear();

const navItems = [
  { to: "/", labelKey: "nav.home" },
  { to: "/courses", labelKey: "nav.courses" },
  { to: "/articles", labelKey: "nav.news" },
  { to: "/contact", labelKey: "nav.contact" },
] as const;

export function Layout() {
  const { locale, t } = useI18n();
  const { isDark, toggle } = useTheme();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuButton = useRef<HTMLButtonElement>(null);

  useDocumentLocale(locale);

  function closeMenu() {
    setMenuOpen(false);
  }

  // Escape closes the open menu and returns focus to its button. Listening on the document (only
  // while the menu is open) keeps the key handler off the non-interactive <header>.
  useEffect(() => {
    if (!menuOpen) return;
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        setMenuOpen(false);
        menuButton.current?.focus();
      }
    }
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [menuOpen]);

  return (
    <div className="site">
      <a href="#main-content" className="skip-link">
        {t("a11y.skipToContent")}
      </a>
      <header className="site-header site-header--public">
        <div className="site-header__inner">
          <NavLink to="/" className="brand" onClick={closeMenu}>
            {t("brand")}
          </NavLink>

          <nav
            id="site-nav"
            className={menuOpen ? "site-nav site-nav--open" : "site-nav"}
            aria-label={t("nav.main")}
          >
            <ul className="nav-list">
              {navItems.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    className={({ isActive }) => (isActive ? "nav-link nav-link--active" : "nav-link")}
                    end={item.to === "/"}
                    onClick={closeMenu}
                  >
                    {t(item.labelKey)}
                  </NavLink>
                </li>
              ))}
              <li className="nav-list__login">
                <NavLink to="/login" className="nav-link" onClick={closeMenu}>
                  {t("nav.login")}
                </NavLink>
              </li>
            </ul>
          </nav>

          <div className="site-header__actions">
            <LanguageSwitcher />
            <button
              type="button"
              className="icon-button"
              onClick={toggle}
              aria-label={t(isDark ? "theme.toLight" : "theme.toDark")}
            >
              {isDark ? <Sun aria-hidden="true" size={20} /> : <Moon aria-hidden="true" size={20} />}
            </button>
            <Link to="/login" className="button button--secondary site-header__login">
              {t("nav.login")}
            </Link>
            <Link to="/trial" className="button button--primary site-header__cta" onClick={closeMenu}>
              {t("nav.trial")}
            </Link>
            <button
              ref={menuButton}
              type="button"
              className="icon-button site-header__menu"
              aria-expanded={menuOpen}
              aria-controls="site-nav"
              aria-label={t(menuOpen ? "nav.menuClose" : "nav.menuOpen")}
              onClick={() => setMenuOpen((open) => !open)}
            >
              {menuOpen ? <X aria-hidden="true" size={22} /> : <Menu aria-hidden="true" size={22} />}
            </button>
          </div>
        </div>
      </header>
      <main id="main-content" className="site-main" tabIndex={-1}>
        <Outlet />
      </main>
      <footer className="site-footer">
        <div className="site-footer__inner">
          <div>
            <Link to="/" className="brand">
              {t("brand")}
            </Link>
            <p>{t("footer.about")}</p>
          </div>
          <nav aria-label={t("footer.links")}>
            <h2>{t("footer.links")}</h2>
            <ul className="site-footer__links">
              {[...navItems, { to: "/trial", labelKey: "nav.trial" } as const].map((item) => (
                <li key={item.to}>
                  <Link to={item.to}>{t(item.labelKey)}</Link>
                </li>
              ))}
            </ul>
          </nav>
          <p className="site-footer__copy">{t("footer.text", { year: currentYear })}</p>
        </div>
      </footer>
    </div>
  );
}
