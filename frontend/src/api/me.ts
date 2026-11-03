import { api } from "./client";
import type { CurrentUser } from "./types";

export const meApi = {
  get: () => api.get<CurrentUser>("/me"),
};
