import { api } from "./client";

export const authApi = {
  // Forces the backend to resolve (and so actually set) the XSRF-TOKEN cookie before any
  // mutating request needs to echo it back - see AuthController#csrf.
  bootstrapCsrf: () => api.get<void>("/auth/csrf"),
  login: (email: string, password: string) => api.post<void>("/auth/login", { email, password }),
  logout: () => api.post<void>("/auth/logout"),
};
