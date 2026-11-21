import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { I18nProvider } from "../i18n/I18nProvider";
import { Layout } from "./Layout";

function renderLayout(path = "/") {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <I18nProvider>
        <Layout />
      </I18nProvider>
    </MemoryRouter>,
  );
}

/** The footer repeats the main links, so header queries are scoped to the banner landmark. */
function header() {
  return within(screen.getByRole("banner"));
}

describe("public Layout", () => {
  it("offers a skip link and a main landmark to jump to", () => {
    renderLayout();

    expect(screen.getByRole("link", { name: "Skip to main content" })).toHaveAttribute("href", "#main-content");
    expect(screen.getByRole("main")).toHaveAttribute("id", "main-content");
  });

  it("renders the main navigation and marks the current page", () => {
    renderLayout("/courses");

    expect(header().getByRole("navigation", { name: "Main navigation" })).toBeInTheDocument();
    expect(header().getByRole("link", { name: "Courses" })).toHaveAttribute("aria-current", "page");
    expect(header().getByRole("link", { name: "Home" })).not.toHaveAttribute("aria-current");
  });

  it("keeps the trial and login actions reachable", () => {
    renderLayout();

    expect(header().getByRole("link", { name: "Book a Trial" })).toHaveAttribute("href", "/trial");
    expect(header().getAllByRole("link", { name: "Log in" })[0]).toHaveAttribute("href", "/login");
  });

  it("opens and closes the mobile menu with its button", async () => {
    const user = userEvent.setup();
    renderLayout();

    const open = screen.getByRole("button", { name: "Open menu" });
    expect(open).toHaveAttribute("aria-expanded", "false");
    expect(open).toHaveAttribute("aria-controls", "site-nav");

    await user.click(open);
    const close = screen.getByRole("button", { name: "Close menu" });
    expect(close).toHaveAttribute("aria-expanded", "true");
    expect(document.getElementById("site-nav")).toHaveClass("site-nav--open");

    await user.click(close);
    expect(screen.getByRole("button", { name: "Open menu" })).toHaveAttribute("aria-expanded", "false");
  });

  it("closes the menu with Escape and returns focus to its button", async () => {
    const user = userEvent.setup();
    renderLayout();
    await user.click(screen.getByRole("button", { name: "Open menu" }));

    await user.keyboard("{Escape}");

    const button = screen.getByRole("button", { name: "Open menu" });
    expect(button).toHaveAttribute("aria-expanded", "false");
    expect(button).toHaveFocus();
  });

  it("closes the menu after choosing a page", async () => {
    const user = userEvent.setup();
    renderLayout();
    await user.click(screen.getByRole("button", { name: "Open menu" }));

    await user.click(header().getByRole("link", { name: "Contact" }));

    expect(screen.getByRole("button", { name: "Open menu" })).toHaveAttribute("aria-expanded", "false");
  });

  it("switches between dark and light themes", async () => {
    const user = userEvent.setup();
    renderLayout();

    await user.click(screen.getByRole("button", { name: "Switch to dark theme" }));
    expect(document.documentElement).toHaveAttribute("data-theme", "dark");

    await user.click(screen.getByRole("button", { name: "Switch to light theme" }));
    expect(document.documentElement).toHaveAttribute("data-theme", "light");
  });

  it("switches the language and the text direction", async () => {
    const user = userEvent.setup();
    renderLayout();

    await user.selectOptions(screen.getByLabelText("Language"), "ar");

    expect(document.documentElement).toHaveAttribute("dir", "rtl");
    expect(document.documentElement).toHaveAttribute("lang", "ar");
    expect(header().getByRole("link", { name: "الرئيسية" })).toBeInTheDocument();
  });
});
