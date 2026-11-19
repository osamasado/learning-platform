export const CONTENT_LOCALES = [
  { code: "en", label: "English", dir: "ltr" },
  { code: "ar", label: "Arabic (العربية)", dir: "rtl" },
  { code: "de", label: "German (Deutsch)", dir: "ltr" },
] as const;

export const STATUS_OPTIONS = [
  { value: "draft", label: "Draft" },
  { value: "published", label: "Published" },
];
