import { type FormEvent, useState } from "react";
import { coursesApi } from "../api/courses";
import { trialBookingsApi } from "../api/trialBookings";
import { useFetch } from "../api/useFetch";
import { ApiError } from "../api/client";
import { LoadingState } from "../components/RequestState";

export function TrialBookingPage() {
  const { data: courses, loading: coursesLoading } = useFetch(() => coursesApi.list(), []);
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
      setErrorMessage(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    }
  }

  if (status === "success") {
    return (
      <section>
        <h1>Trial lesson requested</h1>
        <p role="status">
          Thanks! We received your request and a teacher will reach out to schedule your free trial lesson.
        </p>
      </section>
    );
  }

  return (
    <section>
      <h1>Book a free trial lesson</h1>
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
          <label htmlFor="interestedCourseSlug">Course you're interested in</label>
          {coursesLoading ? (
            <LoadingState label="Loading courses…" />
          ) : (
            <select id="interestedCourseSlug" name="interestedCourseSlug" required defaultValue="">
              <option value="" disabled>
                Select a course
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
          <label htmlFor="message">Anything we should know? (optional)</label>
          <textarea id="message" name="message" rows={4} />
        </div>
        {status === "error" && (
          <p role="alert" className="error-state">
            {errorMessage}
          </p>
        )}
        <button type="submit" className="button button--primary" disabled={status === "submitting"}>
          {status === "submitting" ? "Sending…" : "Request trial lesson"}
        </button>
      </form>
    </section>
  );
}
