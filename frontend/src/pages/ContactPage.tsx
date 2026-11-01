import { type FormEvent, useState } from "react";
import { contactApi } from "../api/contact";
import { ApiError } from "../api/client";

export function ContactPage() {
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
      setErrorMessage(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  if (status === "success") {
    return (
      <section>
        <h1>Message sent</h1>
        <p role="status">Thanks for reaching out &mdash; we'll reply by email soon.</p>
      </section>
    );
  }

  return (
    <section>
      <h1>Contact us</h1>
      <form onSubmit={handleSubmit} className="form">
        <div className="form-field">
          <label htmlFor="fullName">Full name</label>
          <input id="fullName" name="fullName" type="text" required />
        </div>
        <div className="form-field">
          <label htmlFor="email">Email</label>
          <input id="email" name="email" type="email" required />
        </div>
        <div className="form-field">
          <label htmlFor="message">Message</label>
          <textarea id="message" name="message" rows={5} required />
        </div>
        {status === "error" && (
          <p role="alert" className="error-state">
            {errorMessage}
          </p>
        )}
        <button type="submit" className="button button--primary" disabled={status === "submitting"}>
          {status === "submitting" ? "Sending…" : "Send message"}
        </button>
      </form>
    </section>
  );
}
