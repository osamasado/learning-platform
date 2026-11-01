import { api } from "./client";
import type { TrialBookingRequest } from "./types";

export const trialBookingsApi = {
  submit: (request: TrialBookingRequest) => api.post<void>("/public/trial-bookings", request),
};
