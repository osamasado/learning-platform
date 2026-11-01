import { api } from "./client";
import type { ContactRequest } from "./types";

export const contactApi = {
  submit: (request: ContactRequest) => api.post<void>("/public/contact", request),
};
