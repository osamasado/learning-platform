import { useCallback, useMemo, useState, type ReactNode } from "react";
import { I18nContext, type I18n } from "./I18nContext";
import { DEFAULT_LOCALE, isLocale, matchBrowserLanguage, type Locale } from "./locales";
import { DICTIONARIES } from "./messages";

const STORAGE_KEY = "locale";

function initialLocale(): Locale {
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    if (isLocale(stored)) return stored;
  } catch {
    // localStorage may be unavailable (private browsing, blocked site data); fall through.
  }
  return matchBrowserLanguage(navigator.language) ?? DEFAULT_LOCALE;
}

export function I18nProvider({ children }: { children: ReactNode }) {
  const [locale, setLocaleState] = useState<Locale>(initialLocale);

  const setLocale = useCallback((next: Locale) => {
    setLocaleState(next);
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {
      // See initialLocale.
    }
  }, []);

  const value = useMemo<I18n>(() => {
    const dictionary = DICTIONARIES[locale];
    const rules = new Intl.PluralRules(locale);
    const dates = new Intl.DateTimeFormat(locale, { dateStyle: "long", timeZone: "UTC" });
    const languages = new Intl.DisplayNames(locale, { type: "language" });

    const fill = (template: string, vars?: Record<string, string | number>) =>
      template.replace(/\{(\w+)\}/g, (_, name: string) => String(vars?.[name] ?? `{${name}}`));

    return {
      locale,
      setLocale,
      t: (key, vars) => fill(dictionary.messages[key], vars),
      plural: (name, count) => {
        const forms = dictionary.plurals[name];
        return fill(forms[rules.select(count)] ?? forms.other, { count });
      },
      formatDate: (isoDate) => {
        const date = new Date(`${isoDate}T00:00:00Z`);
        return Number.isNaN(date.getTime()) ? isoDate : dates.format(date);
      },
      languageName: (code) => {
        try {
          return languages.of(code) ?? code;
        } catch {
          return code;
        }
      },
    };
  }, [locale, setLocale]);

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}
