import { useEffect } from "react";
import { DEFAULT_LOCALE, directionOf, isLocale, type Locale } from "./locales";

/**
 * Sets the document language and text direction while the calling layout is mounted, and restores the
 * defaults when it unmounts, so whichever area of the app is on screen owns them.
 */
export function useDocumentLocale(locale: Locale | string | null | undefined): void {
  const effective: Locale = isLocale(locale) ? locale : DEFAULT_LOCALE;

  useEffect(() => {
    const root = document.documentElement;
    root.lang = effective;
    root.dir = directionOf(effective);
    return () => {
      root.lang = DEFAULT_LOCALE;
      root.dir = directionOf(DEFAULT_LOCALE);
    };
  }, [effective]);
}
