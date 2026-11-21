import { render } from "@testing-library/react";
import type { ReactElement } from "react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { I18nProvider } from "../i18n/I18nProvider";
import { Elsewhere } from "./Elsewhere";

interface Options {
  /** URL to start at (default "/"). */
  url?: string;
  /** Route pattern the element is mounted on (default: the pathname of `url`), e.g. "/courses/:slug". */
  path?: string;
}

/** Renders a page inside a router and the i18n provider, the way the app mounts public pages. */
export function renderPage(element: ReactElement, { url = "/", path }: Options = {}) {
  const pathname = url.split("?")[0];
  return render(
    <MemoryRouter initialEntries={[url]}>
      <I18nProvider>
        <Routes>
          <Route path={path ?? pathname} element={element} />
          <Route path="*" element={<Elsewhere />} />
        </Routes>
      </I18nProvider>
    </MemoryRouter>,
  );
}
