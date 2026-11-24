import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { notificationSettings, notificationTemplate } from "../test/adminFixtures";
import { renderPage } from "../test/render";
import { AdminSettingsPage } from "./AdminSettingsPage";

vi.mock("../api/admin", () => ({
  adminApi: {
    getNotificationSettings: vi.fn(),
    saveNotificationSettings: vi.fn(),
    sendTestEmail: vi.fn(),
    listNotificationTemplates: vi.fn(),
    saveNotificationTemplate: vi.fn(),
    resetNotificationTemplate: vi.fn(),
  },
}));

beforeEach(() => {
  for (const fn of Object.values(adminApi)) vi.mocked(fn).mockReset();
  vi.mocked(adminApi.getNotificationSettings).mockResolvedValue(notificationSettings());
  vi.mocked(adminApi.listNotificationTemplates).mockResolvedValue([
    notificationTemplate(),
    notificationTemplate({ locale: "de", custom: true, subject: "Neue Anfrage: {{courseSlug}}", body: "Name: {{fullName}}" }),
    notificationTemplate({ locale: "ar" }),
    notificationTemplate({
      type: "lesson_reminder",
      label: "Lesson reminder",
      audience: "Students and teachers",
      subject: "Lesson reminder: {{lessonTitle}}",
      body: "Starts at {{startsAt}}",
      defaultSubject: "Lesson reminder: {{lessonTitle}}",
      defaultBody: "Starts at {{startsAt}}",
      placeholders: [
        { name: "lessonTitle", description: "Title of the lesson", sample: "Greetings" },
        { name: "startsAt", description: "Start of the lesson", sample: "2026-12-01T17:00:00Z" },
      ],
    }),
  ]);
});

async function openPage() {
  const user = userEvent.setup();
  renderPage(<AdminSettingsPage />, { url: "/admin/settings" });
  await screen.findByRole("tablist", { name: "Settings sections" });
  return user;
}

describe("AdminSettingsPage", () => {
  it("shows a loading state, then the four tabs with the email server first", async () => {
    renderPage(<AdminSettingsPage />, { url: "/admin/settings" });
    expect(screen.getByRole("status")).toHaveTextContent("Loading settings…");

    const tabs = await screen.findAllByRole("tab");
    expect(tabs.map((tab) => tab.textContent)).toEqual(["Email server", "Recipients", "Templates", "Delivery"]);
    expect(screen.getByRole("tab", { name: "Email server" })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByLabelText("SMTP server host")).toHaveValue("smtp.school.test");
    expect(screen.getByLabelText("Port")).toHaveValue(587);
    expect(screen.getByLabelText("Sender (from) address")).toHaveValue("noreply@school.test");
  });

  it("shows the error when the settings cannot be loaded", async () => {
    vi.mocked(adminApi.getNotificationSettings).mockRejectedValue(new ApiError(403, "Admins only"));
    renderPage(<AdminSettingsPage />, { url: "/admin/settings" });

    expect(await screen.findByRole("alert")).toHaveTextContent("Admins only");
    expect(screen.queryByRole("tablist")).not.toBeInTheDocument();
  });

  it("switches tabs with a click and with the arrow keys", async () => {
    const user = await openPage();

    await user.click(screen.getByRole("tab", { name: "Recipients" }));
    expect(screen.getByRole("tab", { name: "Recipients" })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByLabelText("Staff notification address(es)")).toBeVisible();
    expect(screen.getByLabelText("SMTP server host")).not.toBeVisible();

    screen.getByRole("tab", { name: "Recipients" }).focus();
    await user.keyboard("{ArrowRight}");
    expect(screen.getByRole("tab", { name: "Templates" })).toHaveAttribute("aria-selected", "true");
    expect(screen.getByRole("tab", { name: "Templates" })).toHaveFocus();

    await user.keyboard("{ArrowRight}{ArrowRight}");
    expect(screen.getByRole("tab", { name: "Email server" })).toHaveAttribute("aria-selected", "true");
    await user.keyboard("{ArrowLeft}");
    expect(screen.getByRole("tab", { name: "Delivery" })).toHaveAttribute("aria-selected", "true");
  });

  it("explains who receives each notification on the recipients tab", async () => {
    const user = await openPage();
    await user.click(screen.getByRole("tab", { name: "Recipients" }));

    expect(screen.getByLabelText("Staff notification address(es)")).toHaveValue("staff@school.test");
    expect(screen.getByText(/Trial lesson request/, { selector: "strong" }).closest("li")).toHaveTextContent(
      "the staff address above",
    );
    expect(screen.getByText(/Lesson reminder/, { selector: "strong" }).closest("li")).toHaveTextContent(
      "Students and teachers",
    );
  });

  it("saves the whole document, keeps edits made on other tabs and never resends the password it did not change",
    async () => {
      const user = await openPage();
      vi.mocked(adminApi.saveNotificationSettings).mockResolvedValue(
        notificationSettings({ sender: "smtp", maxAttempts: 8 }),
      );

      await user.clear(screen.getByLabelText("SMTP server host"));
      await user.type(screen.getByLabelText("SMTP server host"), "mail.example.org");
      await user.click(screen.getByRole("tab", { name: "Recipients" }));
      await user.clear(screen.getByLabelText("Staff notification address(es)"));
      await user.type(screen.getByLabelText("Staff notification address(es)"), "a@school.test, b@school.test");
      await user.click(screen.getByRole("tab", { name: "Delivery" }));
      await user.selectOptions(screen.getByLabelText("How notifications are delivered"), "smtp");
      await user.clear(screen.getByLabelText("Give up after this many failed attempts"));
      await user.type(screen.getByLabelText("Give up after this many failed attempts"), "8");
      await user.click(screen.getByRole("checkbox", { name: /Lesson reminder/ }));
      await user.click(screen.getByRole("button", { name: "Save settings" }));

      expect(adminApi.saveNotificationSettings).toHaveBeenCalledWith({
        sender: "smtp",
        workerEnabled: true,
        maxAttempts: 8,
        staffAddress: "a@school.test, b@school.test",
        fromAddress: "noreply@school.test",
        fromName: "Language School",
        smtp: {
          host: "mail.example.org",
          port: 587,
          username: "mailer",
          password: null,
          clearPassword: false,
          auth: true,
          startTls: true,
        },
        typeEnabled: { trial_booking: true, lesson_reminder: false },
      });
      expect(await screen.findByRole("status")).toHaveTextContent("Settings saved.");
    });

  it("sends a typed password once, clears the field and then shows that one is saved", async () => {
    const user = await openPage();
    vi.mocked(adminApi.saveNotificationSettings).mockResolvedValue(
      notificationSettings({ smtp: { ...notificationSettings().smtp, passwordSet: true } }),
    );

    expect(screen.getByLabelText("Password")).toHaveAttribute("type", "password");
    expect(screen.queryByRole("checkbox", { name: "Remove the saved password" })).not.toBeInTheDocument();
    await user.type(screen.getByLabelText("Password"), "pw-123");
    await user.click(screen.getByRole("button", { name: "Save settings" }));

    expect(vi.mocked(adminApi.saveNotificationSettings).mock.calls[0][0].smtp.password).toBe("pw-123");
    await screen.findByRole("status");
    expect(screen.getByLabelText("Password")).toHaveValue("");
    expect(screen.getByText(/A password is saved/)).toBeInTheDocument();
    expect(screen.getByRole("checkbox", { name: "Remove the saved password" })).toBeInTheDocument();
  });

  it("can remove the saved password", async () => {
    vi.mocked(adminApi.getNotificationSettings).mockResolvedValue(
      notificationSettings({ smtp: { ...notificationSettings().smtp, passwordSet: true } }),
    );
    const user = await openPage();
    vi.mocked(adminApi.saveNotificationSettings).mockResolvedValue(notificationSettings());

    await user.click(screen.getByRole("checkbox", { name: "Remove the saved password" }));
    expect(screen.getByLabelText("Password")).toBeDisabled();
    await user.click(screen.getByRole("button", { name: "Save settings" }));

    const sent = vi.mocked(adminApi.saveNotificationSettings).mock.calls[0][0].smtp;
    expect(sent.clearPassword).toBe(true);
    expect(sent.password).toBeNull();
  });

  it("disables the password field when the server has no encryption key", async () => {
    vi.mocked(adminApi.getNotificationSettings).mockResolvedValue(notificationSettings({ encryptionConfigured: false }));
    await openPage();

    expect(screen.getByLabelText("Password")).toBeDisabled();
    expect(screen.getByText(/APP_SETTINGS_ENCRYPTION_KEY/)).toBeInTheDocument();
  });

  it("disables the username when the server needs no login", async () => {
    const user = await openPage();

    await user.click(screen.getByRole("checkbox", { name: "The server requires a username and password" }));

    expect(screen.getByLabelText("Username")).toBeDisabled();
    expect(screen.getByLabelText("Password")).toBeDisabled();
  });

  it("shows the API error when saving fails and keeps what was typed", async () => {
    const user = await openPage();
    vi.mocked(adminApi.saveNotificationSettings).mockRejectedValue(
      new ApiError(400, "'nope' is not a valid staff email address."),
    );

    await user.type(screen.getByLabelText("SMTP server host"), "x");
    await user.click(screen.getByRole("button", { name: "Save settings" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("not a valid staff email address");
    expect(screen.getByLabelText("SMTP server host")).toHaveValue("smtp.school.test" + "x");
  });

  it("warns when delivery is waiting for configuration", async () => {
    vi.mocked(adminApi.getNotificationSettings).mockResolvedValue(
      notificationSettings({ sender: "smtp", deliveryBlockedReason: "The SMTP server host is not set." }),
    );
    await openPage();

    expect(screen.getByRole("alert")).toHaveTextContent("The SMTP server host is not set.");
    expect(screen.getByRole("alert")).toHaveTextContent("stay pending");
  });

  describe("test email", () => {
    it("reports success", async () => {
      const user = await openPage();
      vi.mocked(adminApi.sendTestEmail).mockResolvedValue({ ok: true, message: "Test email sent to me@example.com." });

      expect(screen.getByRole("button", { name: "Send test email" })).toBeDisabled();
      await user.type(screen.getByLabelText("Send the test to"), "me@example.com");
      await user.click(screen.getByRole("button", { name: "Send test email" }));

      expect(adminApi.sendTestEmail).toHaveBeenCalledWith("me@example.com");
      expect(await screen.findByText("Test email sent to me@example.com.")).toBeInTheDocument();
    });

    it("shows what the mail server said when it refuses", async () => {
      const user = await openPage();
      vi.mocked(adminApi.sendTestEmail).mockResolvedValue({ ok: false, message: "Mail server connection failed" });

      await user.type(screen.getByLabelText("Send the test to"), "me@example.com");
      await user.click(screen.getByRole("button", { name: "Send test email" }));

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "The mail server rejected it: Mail server connection failed",
      );
    });

    it("shows the API error when the settings are incomplete", async () => {
      const user = await openPage();
      vi.mocked(adminApi.sendTestEmail).mockRejectedValue(new ApiError(400, "The SMTP server host is not set."));

      await user.type(screen.getByLabelText("Send the test to"), "me@example.com");
      await user.click(screen.getByRole("button", { name: "Send test email" }));

      expect(await screen.findByRole("alert")).toHaveTextContent("The SMTP server host is not set.");
    });
  });

  describe("templates", () => {
    async function openTemplates() {
      const user = await openPage();
      await user.click(screen.getByRole("tab", { name: "Templates" }));
      await screen.findByLabelText("Subject");
      return user;
    }

    it("lists the notification types and languages and previews the text with sample values", async () => {
      await openTemplates();

      const types = within(screen.getByLabelText("Notification")).getAllByRole("option");
      expect(types.map((option) => option.textContent)).toEqual(["Trial lesson request", "Lesson reminder"]);
      expect(screen.getByLabelText("Subject")).toHaveValue("New trial lesson request: {{courseSlug}}");
      expect(screen.getByText("This is the built-in text.", { exact: false })).toBeInTheDocument();
      const preview = screen.getByRole("region", { name: "Preview" });
      expect(within(preview).getByText("New trial lesson request: german-a1")).toBeInTheDocument();
      expect(preview).toHaveTextContent("Name: Tina Trial");
      expect(screen.getByText("{{fullName}}", { selector: "code" })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Reset to default" })).toBeDisabled();
    });

    it("updates the preview while typing", async () => {
      const user = await openTemplates();

      await user.clear(screen.getByLabelText("Subject"));
      await user.type(screen.getByLabelText("Subject"), "Hello there");
      await user.clear(screen.getByLabelText("Message"));
      await user.type(screen.getByLabelText("Message"), "Hi there");

      expect(within(screen.getByRole("region", { name: "Preview" })).getByText("Hello there")).toBeInTheDocument();
    });

    it("switches type and language, and flags what is custom or falls back to English", async () => {
      const user = await openTemplates();

      await user.selectOptions(screen.getByLabelText("Language"), "de");
      expect(screen.getByLabelText("Subject")).toHaveValue("Neue Anfrage: {{courseSlug}}");
      expect(screen.getByText("This language uses your own text.", { exact: false })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Reset to default" })).toBeEnabled();

      await user.selectOptions(screen.getByLabelText("Language"), "ar");
      expect(screen.getByText("No text for this language yet: the English text is used.", { exact: false }))
        .toBeInTheDocument();
      expect(screen.getByLabelText("Subject")).toHaveAttribute("dir", "rtl");

      await user.selectOptions(screen.getByLabelText("Notification"), "lesson_reminder");
      await user.selectOptions(screen.getByLabelText("Language"), "en");
      expect(screen.getByLabelText("Subject")).toHaveValue("Lesson reminder: {{lessonTitle}}");
    });

    it("saves a text and then allows resetting it", async () => {
      const user = await openTemplates();
      vi.mocked(adminApi.saveNotificationTemplate).mockResolvedValue(
        notificationTemplate({ custom: true, subject: "Custom {{fullName}}", body: "Custom body" }),
      );

      await user.clear(screen.getByLabelText("Subject"));
      await user.type(screen.getByLabelText("Subject"), "Custom {{{{fullName}}");
      await user.clear(screen.getByLabelText("Message"));
      await user.type(screen.getByLabelText("Message"), "Custom body");
      await user.click(screen.getByRole("button", { name: "Save text" }));

      expect(adminApi.saveNotificationTemplate).toHaveBeenCalledWith("trial_booking", "en", {
        subject: "Custom {{fullName}}",
        body: "Custom body",
      });
      expect(await screen.findByRole("status")).toHaveTextContent("Saved the en text of “Trial lesson request”.");
      expect(screen.getByRole("button", { name: "Reset to default" })).toBeEnabled();

      vi.mocked(adminApi.resetNotificationTemplate).mockResolvedValue(notificationTemplate());
      await user.click(screen.getByRole("button", { name: "Reset to default" }));

      expect(adminApi.resetNotificationTemplate).toHaveBeenCalledWith("trial_booking", "en");
      expect(await screen.findByText(/Reset the en text of “Trial lesson request” to the default\./))
        .toBeInTheDocument();
      expect(screen.getByLabelText("Subject")).toHaveValue("New trial lesson request: {{courseSlug}}");
      expect(screen.getByRole("button", { name: "Reset to default" })).toBeDisabled();
    });

    it("shows the API error for an unknown placeholder", async () => {
      const user = await openTemplates();
      vi.mocked(adminApi.saveNotificationTemplate).mockRejectedValue(
        new ApiError(400, "Unknown placeholder(s) {{password}}."),
      );

      await user.click(screen.getByRole("button", { name: "Save text" }));

      expect(await screen.findByRole("alert")).toHaveTextContent("Unknown placeholder(s) {{password}}.");
    });

    it("shows an error when the texts cannot be loaded", async () => {
      vi.mocked(adminApi.listNotificationTemplates).mockRejectedValue(new ApiError(500, "Texts unavailable"));
      const user = await openPage();

      await user.click(screen.getByRole("tab", { name: "Templates" }));

      expect(await screen.findByText("Texts unavailable")).toBeInTheDocument();
    });
  });
});
