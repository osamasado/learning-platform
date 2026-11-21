import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { authApi } from "../api/auth";
import { ApiError } from "../api/client";
import { meApi } from "../api/me";
import type { CurrentUser } from "../api/types";

interface AuthContextValue {
  user: CurrentUser | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [loading, setLoading] = useState(true);

  const refresh = useCallback(async () => {
    try {
      setUser(await meApi.get());
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        setUser(null);
      } else {
        throw err;
      }
    }
  }, []);

  useEffect(() => {
    // Must happen before refresh(), since login (a later mutating request) needs the
    // XSRF-TOKEN cookie this sets to already be there.
    authApi
      .bootstrapCsrf()
      .then(refresh)
      .catch(() => {
        // The session check failed for a reason other than "not signed in" (for example the API is
        // unreachable). Leave the visitor signed out instead of leaving an unhandled rejection.
      })
      .finally(() => setLoading(false));
  }, [refresh]);

  async function login(email: string, password: string) {
    await authApi.login(email, password);
    await refresh();
  }

  async function logout() {
    await authApi.logout();
    setUser(null);
  }

  return <AuthContext.Provider value={{ user, loading, login, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return context;
}
