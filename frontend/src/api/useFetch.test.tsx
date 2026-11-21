import { renderHook, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { ApiError } from "./client";
import { useFetch } from "./useFetch";

describe("useFetch", () => {
  it("starts loading and then exposes the data", async () => {
    const { result } = renderHook(() => useFetch(() => Promise.resolve(["a", "b"]), []));

    expect(result.current.loading).toBe(true);
    expect(result.current.data).toBeNull();

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.data).toEqual(["a", "b"]);
    expect(result.current.error).toBeNull();
  });

  it("exposes the message and reason of an API error", async () => {
    const { result } = renderHook(() =>
      useFetch(() => Promise.reject(new ApiError(423, "Locked", "not_started")), []),
    );

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toBe("Locked");
    expect(result.current.errorReason).toBe("not_started");
    expect(result.current.data).toBeNull();
  });

  it("uses a generic message for unexpected errors", async () => {
    const { result } = renderHook(() => useFetch(() => Promise.reject(new Error("network down")), []));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toBe("Something went wrong. Please try again.");
    expect(result.current.errorReason).toBeNull();
  });

  it("refetches when its dependencies change", async () => {
    const fetcher = vi.fn((id: number) => Promise.resolve(`item ${id}`));
    const { result, rerender } = renderHook(({ id }) => useFetch(() => fetcher(id), [id]), {
      initialProps: { id: 1 },
    });
    await waitFor(() => expect(result.current.data).toBe("item 1"));

    rerender({ id: 2 });

    await waitFor(() => expect(result.current.data).toBe("item 2"));
    expect(fetcher).toHaveBeenCalledTimes(2);
  });

  it("ignores a response that arrives after the component unmounted", async () => {
    let resolve: (value: string) => void = () => undefined;
    const pending = new Promise<string>((r) => {
      resolve = r;
    });
    const { result, unmount } = renderHook(() => useFetch(() => pending, []));

    unmount();
    resolve("late");

    await pending;
    expect(result.current.data).toBeNull();
  });
});
