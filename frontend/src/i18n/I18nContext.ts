import { createContext } from "react";
import type { Locale } from "./locales";
import type { MessageKey, PluralName } from "./messages";

export interface I18n {
  locale: Locale;
  setLocale: (locale: Locale) => void;
  /** Looks up a message and replaces `{name}` placeholders with the given values. */
  t: (key: MessageKey, vars?: Record<string, string | number>) => string;
  /** Picks the plural form of a counted noun (for example weeks) for the current locale. */
  plural: (name: PluralName, count: number) => string;
  formatDate: (isoDate: string) => string;
  languageName: (code: string) => string;
}

export const I18nContext = createContext<I18n | null>(null);
