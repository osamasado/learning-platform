import { useEffect, useState } from "react";
import { ApiError } from "./client";

interface FetchState<T> {
  data: T | null;
  error: string | null;
  /** Machine readable problem code (for example a lesson lock reason), when the API sent one. */
  errorReason: string | null;
  loading: boolean;
}

export function useFetch<T>(fetcher: () => Promise<T>, deps: unknown[]): FetchState<T> {
  const [state, setState] = useState<FetchState<T>>({ data: null, error: null, errorReason: null, loading: true });

  useEffect(() => {
    let cancelled = false;
    setState({ data: null, error: null, errorReason: null, loading: true });

    fetcher()
      .then((data) => {
        if (!cancelled) setState({ data, error: null, errorReason: null, loading: false });
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        const message = err instanceof ApiError ? err.message : "Something went wrong. Please try again.";
        setState({
          data: null,
          error: message,
          errorReason: err instanceof ApiError ? err.reason : null,
          loading: false,
        });
      });

    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  return state;
}
