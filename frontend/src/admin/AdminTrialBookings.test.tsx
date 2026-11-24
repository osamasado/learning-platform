import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import { adminTrialBooking } from "../test/adminFixtures";
import { renderPage } from "../test/render";
import { AdminTrialBookingsPage } from "./AdminTrialBookingsPage";

vi.mock("../api/admin", () => ({
  adminApi: { listTrialBookings: vi.fn(), updateTrialBookingStatus: vi.fn() },
}));

beforeEach(() => {
  vi.mocked(adminApi.listTrialBookings).mockReset();
  vi.mocked(adminApi.updateTrialBookingStatus).mockReset();
});

describe("AdminTrialBookingsPage", () => {
  it("lists the requests with a mail link and filters them by status", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listTrialBookings).mockResolvedValue([
      adminTrialBooking(),
      adminTrialBooking({ id: "t2", fullName: "Kim Visitor", email: "kim@example.test", message: null, status: "contacted" }),
    ]);

    renderPage(<AdminTrialBookingsPage />, { url: "/admin/trial-bookings" });
    expect(screen.getByRole("status")).toHaveTextContent("Loading trial requests…");

    expect(await screen.findByText("Tina Trial")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "tina@example.test" })).toHaveAttribute("href", "mailto:tina@example.test");
    expect(screen.getByText("Weekday evenings, please.")).toBeInTheDocument();
    expect(screen.getByText("—")).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText("Filter by status"), "contacted");

    expect(screen.queryByText("Tina Trial")).not.toBeInTheDocument();
    expect(screen.getByText("Kim Visitor")).toBeInTheDocument();
    expect(adminApi.listTrialBookings).toHaveBeenCalledTimes(1);
  });

  it("explains when nothing matches and shows a load error", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listTrialBookings).mockResolvedValueOnce([adminTrialBooking()]);
    const { unmount } = renderPage(<AdminTrialBookingsPage />, { url: "/admin/trial-bookings" });
    await screen.findByText("Tina Trial");
    await user.selectOptions(screen.getByLabelText("Filter by status"), "converted");
    expect(screen.getByText("No trial requests match this filter.")).toBeInTheDocument();
    unmount();

    vi.mocked(adminApi.listTrialBookings).mockRejectedValueOnce(new ApiError(500, "Requests unavailable"));
    renderPage(<AdminTrialBookingsPage />, { url: "/admin/trial-bookings" });
    expect(await screen.findByRole("alert")).toHaveTextContent("Requests unavailable");
  });

  it("saves a status change and reloads the list", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listTrialBookings)
      .mockResolvedValueOnce([adminTrialBooking()])
      .mockResolvedValueOnce([adminTrialBooking({ status: "contacted" })]);
    vi.mocked(adminApi.updateTrialBookingStatus).mockResolvedValue(adminTrialBooking({ status: "contacted" }));

    renderPage(<AdminTrialBookingsPage />, { url: "/admin/trial-bookings" });
    await user.selectOptions(await screen.findByLabelText("Status of the request from Tina Trial"), "contacted");

    expect(adminApi.updateTrialBookingStatus).toHaveBeenCalledWith("t1", "contacted");
    expect(await screen.findByRole("status")).toHaveTextContent("Marked the request from Tina Trial as contacted.");
    expect(await screen.findByLabelText("Status of the request from Tina Trial")).toHaveValue("contacted");
    expect(adminApi.listTrialBookings).toHaveBeenCalledTimes(2);
  });

  it("shows the error when a status change fails and keeps the list", async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listTrialBookings).mockResolvedValue([adminTrialBooking()]);
    vi.mocked(adminApi.updateTrialBookingStatus).mockRejectedValue(new ApiError(404, "No trial booking found"));

    renderPage(<AdminTrialBookingsPage />, { url: "/admin/trial-bookings" });
    await user.selectOptions(await screen.findByLabelText("Status of the request from Tina Trial"), "cancelled");

    expect(await screen.findByRole("alert")).toHaveTextContent("No trial booking found");
    expect(screen.getByText("Tina Trial")).toBeInTheDocument();
    expect(adminApi.listTrialBookings).toHaveBeenCalledTimes(1);
  });
});
