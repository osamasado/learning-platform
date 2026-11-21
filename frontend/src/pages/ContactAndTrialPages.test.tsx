import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { contactApi } from "../api/contact";
import { coursesApi } from "../api/courses";
import { trialBookingsApi } from "../api/trialBookings";
import { course } from "../test/fixtures";
import { renderPage } from "../test/render";
import { ContactPage } from "./ContactPage";
import { TrialBookingPage } from "./TrialBookingPage";

vi.mock("../api/contact", () => ({ contactApi: { submit: vi.fn() } }));
vi.mock("../api/trialBookings", () => ({ trialBookingsApi: { submit: vi.fn() } }));
vi.mock("../api/courses", () => ({ coursesApi: { list: vi.fn(), getBySlug: vi.fn() } }));

beforeEach(() => {
  vi.mocked(contactApi.submit).mockReset().mockResolvedValue(undefined);
  vi.mocked(trialBookingsApi.submit).mockReset().mockResolvedValue(undefined);
  vi.mocked(coursesApi.list)
    .mockReset()
    .mockResolvedValue([course(), course({ slug: "business-english", title: "Business English" })]);
});

describe("ContactPage", () => {
  async function fillIn(user: ReturnType<typeof userEvent.setup>) {
    await user.type(screen.getByLabelText("Full name"), "Dev Student");
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.type(screen.getByLabelText("Message"), "Hello there");
  }

  it("labels every field and requires them", () => {
    renderPage(<ContactPage />, { url: "/contact" });

    for (const label of ["Full name", "Email", "Message"]) {
      expect(screen.getByLabelText(label)).toBeRequired();
    }
  });

  it("sends the message and thanks the visitor", async () => {
    const user = userEvent.setup();
    renderPage(<ContactPage />, { url: "/contact" });
    await fillIn(user);

    await user.click(screen.getByRole("button", { name: "Send message" }));

    expect(contactApi.submit).toHaveBeenCalledWith({
      fullName: "Dev Student",
      email: "dev@example.test",
      message: "Hello there",
    });
    expect(await screen.findByRole("status")).toHaveTextContent("Thanks for reaching out");
    expect(screen.getByRole("heading", { name: "Message sent" })).toBeInTheDocument();
  });

  it("disables the button while sending", async () => {
    const user = userEvent.setup();
    vi.mocked(contactApi.submit).mockReturnValue(new Promise(() => undefined));
    renderPage(<ContactPage />, { url: "/contact" });
    await fillIn(user);

    await user.click(screen.getByRole("button", { name: "Send message" }));

    expect(await screen.findByRole("button", { name: "Sending…" })).toBeDisabled();
  });

  it("shows the API error and lets the visitor try again", async () => {
    const user = userEvent.setup();
    vi.mocked(contactApi.submit).mockRejectedValueOnce(new ApiError(429, "Too many requests"));
    renderPage(<ContactPage />, { url: "/contact" });
    await fillIn(user);

    await user.click(screen.getByRole("button", { name: "Send message" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Too many requests");
    expect(screen.getByRole("button", { name: "Send message" })).toBeEnabled();
  });

  it("shows a generic error for unexpected failures", async () => {
    const user = userEvent.setup();
    vi.mocked(contactApi.submit).mockRejectedValueOnce(new Error("offline"));
    renderPage(<ContactPage />, { url: "/contact" });
    await fillIn(user);

    await user.click(screen.getByRole("button", { name: "Send message" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });
});

describe("TrialBookingPage", () => {
  it("offers the published courses to choose from", async () => {
    renderPage(<TrialBookingPage />, { url: "/trial" });
    expect(screen.getByRole("status")).toBeInTheDocument();

    const select = await screen.findByLabelText("Course you're interested in");
    expect(select).toBeRequired();
    expect(screen.getAllByRole("option").map((option) => option.textContent)).toEqual([
      "Select a course",
      "German A1",
      "Business English",
    ]);
  });

  it("books the trial lesson with the chosen course", async () => {
    const user = userEvent.setup();
    renderPage(<TrialBookingPage />, { url: "/trial" });
    await user.type(screen.getByLabelText("Full name"), "Dev Student");
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.selectOptions(await screen.findByLabelText("Course you're interested in"), "business-english");
    await user.type(screen.getByLabelText("Anything we should know? (optional)"), "Evenings please");

    await user.click(screen.getByRole("button", { name: "Request trial lesson" }));

    await waitFor(() =>
      expect(trialBookingsApi.submit).toHaveBeenCalledWith({
        fullName: "Dev Student",
        email: "dev@example.test",
        interestedCourseSlug: "business-english",
        message: "Evenings please",
      }),
    );
    expect(await screen.findByRole("heading", { name: "Trial lesson requested" })).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Thanks!");
  });

  it("shows the API error", async () => {
    const user = userEvent.setup();
    vi.mocked(trialBookingsApi.submit).mockRejectedValueOnce(new ApiError(400, "Unknown course"));
    renderPage(<TrialBookingPage />, { url: "/trial" });
    await user.type(screen.getByLabelText("Full name"), "Dev Student");
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.selectOptions(await screen.findByLabelText("Course you're interested in"), "german-a1");

    await user.click(screen.getByRole("button", { name: "Request trial lesson" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Unknown course");
  });

  it("shows a generic error for unexpected failures", async () => {
    const user = userEvent.setup();
    vi.mocked(trialBookingsApi.submit).mockRejectedValueOnce(new Error("offline"));
    renderPage(<TrialBookingPage />, { url: "/trial" });
    await user.type(screen.getByLabelText("Full name"), "Dev Student");
    await user.type(screen.getByLabelText("Email"), "dev@example.test");
    await user.selectOptions(await screen.findByLabelText("Course you're interested in"), "german-a1");

    await user.click(screen.getByRole("button", { name: "Request trial lesson" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong. Please try again.");
  });
});
