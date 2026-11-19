import { type FormEvent, useState } from "react";
import { coursesApi } from "../api/courses";
import { trialBookingsApi } from "../api/trialBookings";
import { useFetch } from "../api/useFetch";
import { ApiError } from "../api/client";
import { LoadingState } from "../components/RequestState";
import { useI18n } from "../i18n/useI18n";
import { usePageMeta } from "../seo/usePageMeta";

export function TrialBookingPage() {
  const { locale, t } = useI18n();
  usePageMeta({ title: t("trial.title"), description: t("meta.trial") });
  const { data: courses, loading: coursesLoading } = useFetch(() => coursesApi.list(locale), [locale]);
  const [status, setStatus] = useState<"idle" | "submitting" | "success" | "error">("idle");
  const [errorMessage, setErrorMessage] = useState("");

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    setStatus("submitting");
    setErrorMessage("");

    try {
      await trialBookingsApi.submit({
        fullName: String(form.get("fullName") ?? ""),
        email: String(form.get("email") ?? ""),
        interestedCourseSlug: String(form.get("interestedCourseSlug") ?? ""),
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
        <h1>{t("trial.successTitle")}</h1>
        <p role="status">{t("trial.successText")}</p>
      </section>
    );
  }

  return (
    <section>
      <h1>{t("trial.title")}</h1>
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
          <label htmlFor="interestedCourseSlug">{t("trial.course")}</label>
          {coursesLoading ? (
            <LoadingState label={t("courses.loading")} />
          ) : (
            <select id="interestedCourseSlug" name="interestedCourseSlug" required defaultValue="">
              <option value="" disabled>
                {t("trial.selectCourse")}
              </option>
              {courses?.map((course) => (
                <option key={course.slug} value={course.slug}>
                  {course.title}
                </option>
              ))}
            </select>
          )}
        </div>
        <div className="form-field">
          <label htmlFor="message">{t("trial.message")}</label>
          <textarea id="message" name="message" rows={4} />
        </div>
        {status === "error" && (
          <p role="alert" className="error-state">
            {errorMessage}
          </p>
        )}
        <button type="submit" className="button button--primary" disabled={status === "submitting"}>
          {status === "submitting" ? t("form.sending") : t("trial.submit")}
        </button>
      </form>
    </section>
  );
}
