import type { I18n } from "../i18n/I18nContext";

const LEVEL_KEYS = {
  beginner: "level.beginner",
  intermediate: "level.intermediate",
  advanced: "level.advanced",
} as const;

/** Translates the level names the catalog uses; any other value is shown as the API sent it. */
export function levelLabel(level: string, t: I18n["t"]): string {
  const key = LEVEL_KEYS[level.toLowerCase() as keyof typeof LEVEL_KEYS];
  return key ? t(key) : level;
}
