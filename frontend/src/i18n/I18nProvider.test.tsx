import { act, render, renderHook, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { ReactNode } from "react";
import { describe, expect, it } from "vitest";
import { I18nProvider } from "./I18nProvider";
import { LanguageSwitcher } from "./LanguageSwitcher";
import { useDocumentLocale } from "./useDocumentLocale";
import { useI18n } from "./useI18n";
import { DICTIONARIES } from "./messages";

function wrapper({ children }: { children: ReactNode }) {
  return <I18nProvider>{children}</I18nProvider>;
}

describe("I18nProvider", () => {
  it("starts from the stored locale", () => {
    localStorage.setItem("locale", "de");
    const { result } = renderHook(() => useI18n(), { wrapper });

    expect(result.current.locale).toBe("de");
    expect(result.current.t("nav.courses")).toBe("Kurse");
  });

  it("falls back to the browser language, then to English", () => {
    const { result } = renderHook(() => useI18n(), { wrapper });

    // jsdom reports en-US.
    expect(result.current.locale).toBe("en");
  });

  it("ignores an unsupported stored locale", () => {
    localStorage.setItem("locale", "fr");
    const { result } = renderHook(() => useI18n(), { wrapper });

    expect(result.current.locale).toBe("en");
  });

  it("fills placeholders and keeps unknown ones visible", () => {
    const { result } = renderHook(() => useI18n(), { wrapper });

    expect(result.current.t("footer.text", { year: 2030 })).toContain("2030");
    expect(result.current.t("footer.text")).toContain("{year}");
  });

  it("picks plural forms per language", () => {
    const { result } = renderHook(() => useI18n(), { wrapper });

    expect(result.current.plural("weeks", 1)).toBe("1 week");
    expect(result.current.plural("weeks", 8)).toBe("8 weeks");
  });

  it("uses Arabic plural categories after switching language", () => {
    const { result } = renderHook(() => useI18n(), { wrapper });

    act(() => result.current.setLocale("ar"));

    expect(result.current.plural("weeks", 2)).toBe("أسبوعان");
    expect(result.current.plural("weeks", 3)).toBe("3 أسابيع");
    expect(localStorage.getItem("locale")).toBe("ar");
  });

  it("formats ISO dates in the active locale and leaves bad input alone", () => {
    const { result } = renderHook(() => useI18n(), { wrapper });

    expect(result.current.formatDate("2026-11-20")).toBe("November 20, 2026");
    expect(result.current.formatDate("not-a-date")).toBe("not-a-date");
  });

  it("names languages and survives invalid codes", () => {
    const { result } = renderHook(() => useI18n(), { wrapper });

    expect(result.current.languageName("de")).toBe("German");
    expect(result.current.languageName("not a code")).toBe("not a code");
  });

  it("throws when used outside the provider", () => {
    expect(() => renderHook(() => useI18n())).toThrow("inside an I18nProvider");
  });
});

describe("LanguageSwitcher", () => {
  it("lists every locale and switches the language", async () => {
    const user = userEvent.setup();
    render(
      <I18nProvider>
        <LanguageSwitcher />
      </I18nProvider>,
    );

    const select = screen.getByLabelText("Language");
    expect(screen.getAllByRole("option").map((option) => option.textContent)).toEqual([
      "English",
      "العربية",
      "Deutsch",
    ]);

    await user.selectOptions(select, "de");

    expect(screen.getByLabelText("Sprache")).toHaveValue("de");
    expect(localStorage.getItem("locale")).toBe("de");
  });
});

describe("useDocumentLocale", () => {
  it("sets language and direction, and restores the defaults on unmount", () => {
    const { unmount, rerender } = renderHook(({ locale }) => useDocumentLocale(locale), {
      initialProps: { locale: "ar" as string | null },
    });

    expect(document.documentElement).toHaveAttribute("lang", "ar");
    expect(document.documentElement).toHaveAttribute("dir", "rtl");

    rerender({ locale: "de" });
    expect(document.documentElement).toHaveAttribute("lang", "de");
    expect(document.documentElement).toHaveAttribute("dir", "ltr");

    unmount();
    expect(document.documentElement).toHaveAttribute("lang", "en");
    expect(document.documentElement).toHaveAttribute("dir", "ltr");
  });

  it("falls back to English for an unknown locale", () => {
    renderHook(() => useDocumentLocale("fr"));

    expect(document.documentElement).toHaveAttribute("lang", "en");
  });
});

describe("dictionaries", () => {
  it("define the same message keys in every language", () => {
    const english = Object.keys(DICTIONARIES.en.messages).sort();

    expect(Object.keys(DICTIONARIES.ar.messages).sort()).toEqual(english);
    expect(Object.keys(DICTIONARIES.de.messages).sort()).toEqual(english);
  });

  it("never leave a translation empty", () => {
    for (const dictionary of Object.values(DICTIONARIES)) {
      for (const [key, value] of Object.entries(dictionary.messages)) {
        expect(value.trim(), key).not.toBe("");
      }
    }
  });
});
