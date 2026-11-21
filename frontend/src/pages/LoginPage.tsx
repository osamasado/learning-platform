import { type FormEvent, useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { ApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";

function dashboardPathForRole(role: string): string {
  if (role === "admin") return "/admin";
  if (role === "teacher") return "/teacher";
  if (role === "student") return "/student";
  return "/";
}

export function LoginPage() {
  const { t } = useI18n();
  usePageMeta({ title: t("login.title"), noindex: true });
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [status, setStatus] = useState<"idle" | "submitting" | "error">("idle");
  const [errorMessage, setErrorMessage] = useState("");

  if (user) {
    const from = (location.state as { from?: Location })?.from?.pathname ?? dashboardPathForRole(user.role);
    return <Navigate to={from} replace />;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setStatus("submitting");
    setErrorMessage("");

    try {
      await login(String(form.get("email") ?? ""), String(form.get("password") ?? ""));
      // navigate() may return a promise; the redirect needs no follow-up, so it is explicitly ignored.
      void navigate((location.state as { from?: Location })?.from?.pathname ?? "/", { replace: true });
    } catch (err) {
      setStatus("error");
      setErrorMessage(err instanceof ApiError ? err.message : t("common.error"));
    }
  }

  return (
    <section>
      <h1>{t("login.title")}</h1>
      <form onSubmit={handleSubmit} className="form">
        <div className="form-field">
          <label htmlFor="email">{t("form.email")}</label>
          <input id="email" name="email" type="email" required autoComplete="email" dir="auto" />
        </div>
        <div className="form-field">
          <label htmlFor="password">{t("login.password")}</label>
          <input id="password" name="password" type="password" required autoComplete="current-password" />
        </div>
        {status === "error" && (
          <p role="alert" className="error-state">
            {errorMessage}
          </p>
        )}
        <button type="submit" className="button button--primary" disabled={status === "submitting"}>
          {status === "submitting" ? t("login.submitting") : t("login.submit")}
        </button>
      </form>
    </section>
  );
}
