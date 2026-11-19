export const LOCALES = [
  { code: "en", label: "English", dir: "ltr" },
  { code: "ar", label: "العربية", dir: "rtl" },
  { code: "de", label: "Deutsch", dir: "ltr" },
] as const;

export type Locale = (typeof LOCALES)[number]["code"];

export const DEFAULT_LOCALE: Locale = "en";

export function isLocale(value: string | null | undefined): value is Locale {
  return LOCALES.some((locale) => locale.code === value);
}

export function directionOf(locale: Locale): "ltr" | "rtl" {
  return LOCALES.find((l) => l.code === locale)?.dir ?? "ltr";
}

/** Picks a supported locale from a browser language tag such as "de-AT"; null when unsupported. */
export function matchBrowserLanguage(tag: string | undefined): Locale | null {
  const language = tag?.toLowerCase().split("-")[0];
  return isLocale(language) ? language : null;
}
