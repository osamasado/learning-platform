import type { Locale } from "./locales";
import ar from "./locales/ar.json";
import de from "./locales/de.json";
import en from "./locales/en.json";

/** English is the source of truth: every other locale must define exactly these keys. */
export type MessageKey = keyof typeof en.messages;
type Messages = Record<MessageKey, string>;

/** CLDR plural forms; `other` is required, the rest only where the language distinguishes them. */
export interface PluralForms {
  zero?: string;
  one?: string;
  two?: string;
  few?: string;
  many?: string;
  other: string;
}

export type PluralName = "weeks";

export interface Dictionary {
  messages: Messages;
  plurals: Record<PluralName, PluralForms>;
}

// The translations live in ./locales/*.json (data, not code). Assigning them to `Dictionary` makes the
// compiler fail the build when a locale is missing a key or a plural form.
const dictionaries: Record<Locale, Dictionary> = { en, ar, de };

export const DICTIONARIES = dictionaries;
