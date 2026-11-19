import { type FormEvent, useState } from "react";
import { contactApi } from "../api/contact";
import { ApiError } from "../api/client";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";

export function ContactPage() {
  const { t } = useI18n();
  usePageMeta({ title: t("contact.title"), description: t("meta.contact") });
  const [status, setStatus] = useState<"idle" | "submitting" | "success" | "error">("idle");
  const [errorMessage, setErrorMessage] = useState("");

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    setStatus("submitting");
    setErrorMessage("");

    try {
      await contactApi.submit({
        fullName: String(form.get("fullName") ?? ""),
        email: String(form.get("email") ?? ""),
        message: String(form.get("message") ?? ""),
      });
      setStatus("success");
      formElement.reset();
    } catch (err) {
      setStatus("error");
      setErrorMessage(err instanceof ApiError ? err.message : t("common.error"));
    }
  }

  if (status === "success") {
    return (
      <section>
        <h1>{t("contact.successTitle")}</h1>
        <p role="status">{t("contact.successText")}</p>
      </section>
    );
  }

  return (
    <section>
      <h1>{t("contact.title")}</h1>
      <form onSubmit={handleSubmit} className="form">
        <div className="form-field">
          <label htmlFor="fullName">{t("form.fullName")}</label>
          <input id="fullName" name="fullName" type="text" required />
        </div>
        <div className="form-field">
          <label htmlFor="email">{t("form.email")}</label>
          <input id="email" name="email" type="email" required dir="auto" />
        </div>
        <div className="form-field">
          <label htmlFor="message">{t("form.message")}</label>
          <textarea id="message" name="message" rows={5} required />
        </div>
        {status === "error" && (
          <p role="alert" className="error-state">
            {errorMessage}
          </p>
        )}
        <button type="submit" className="button button--primary" disabled={status === "submitting"}>
          {status === "submitting" ? t("form.sending") : t("contact.send")}
        </button>
      </form>
    </section>
  );
}
