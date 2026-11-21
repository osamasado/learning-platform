import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError, api } from "./client";

const fetchMock = vi.fn();

function respond(status: number, body?: unknown) {
  const text = body === undefined ? "" : JSON.stringify(body);
  return Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    text: () => Promise.resolve(text),
    json: () => (text ? Promise.resolve(JSON.parse(text)) : Promise.reject(new SyntaxError("no body"))),
  });
}

function lastRequest() {
  const [url, init] = fetchMock.mock.calls.at(-1) as [string, RequestInit & { headers: Record<string, string> }];
  return { url, init };
}

beforeEach(() => {
  fetchMock.mockReset();
  vi.stubGlobal("fetch", fetchMock);
  document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT";
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("api client", () => {
  it("sends credentialed GET requests to the API base URL and parses JSON", async () => {
    fetchMock.mockReturnValue(respond(200, [{ slug: "german-a1" }]));

    await expect(api.get("/public/courses")).resolves.toEqual([{ slug: "german-a1" }]);

    const { url, init } = lastRequest();
    expect(url).toMatch(/\/public\/courses$/);
    expect(init.credentials).toBe("include");
    expect(init.headers["Content-Type"]).toBe("application/json");
    expect(init.headers["X-XSRF-TOKEN"]).toBeUndefined();
  });

  it("returns undefined for an empty response body", async () => {
    fetchMock.mockReturnValue(respond(204));

    await expect(api.post("/auth/logout")).resolves.toBeUndefined();
  });

  it("echoes the CSRF cookie on mutating requests", async () => {
    document.cookie = "XSRF-TOKEN=abc%2F123";
    fetchMock.mockReturnValue(respond(200, {}));

    await api.post("/auth/login", { email: "a@b.test", password: "pw" });

    const { init } = lastRequest();
    expect(init.method).toBe("POST");
    expect(init.headers["X-XSRF-TOKEN"]).toBe("abc/123");
    expect(init.body).toBe(JSON.stringify({ email: "a@b.test", password: "pw" }));
  });

  it.each([
    ["put", "PUT"],
    ["patch", "PATCH"],
  ] as const)("uses %s with a JSON body", async (name, method) => {
    fetchMock.mockReturnValue(respond(200, {}));

    await api[name]("/things/1", { a: 1 });

    expect(lastRequest().init.method).toBe(method);
    expect(lastRequest().init.body).toBe('{"a":1}');
  });

  it("sends no body for a bodiless POST, PUT and PATCH", async () => {
    fetchMock.mockReturnValue(respond(200, {}));

    await api.post("/a");
    expect(lastRequest().init.body).toBeUndefined();
    await api.put("/a");
    expect(lastRequest().init.body).toBeUndefined();
    await api.patch("/a");
    expect(lastRequest().init.body).toBeUndefined();
  });

  it("uses DELETE", async () => {
    fetchMock.mockReturnValue(respond(200, {}));

    await api.delete("/things/1");

    expect(lastRequest().init.method).toBe("DELETE");
  });

  it("lets the browser set the multipart content type", async () => {
    fetchMock.mockReturnValue(respond(200, {}));
    const form = new FormData();
    form.append("file", new Blob(["x"]), "x.txt");

    await api.postForm("/upload", form);

    const { init } = lastRequest();
    expect(init.body).toBe(form);
    expect(init.headers["Content-Type"]).toBeUndefined();
  });

  it("turns problem responses into ApiError with status, detail and reason", async () => {
    fetchMock.mockReturnValue(respond(423, { detail: "Lesson is locked", reason: "previous_lesson_incomplete" }));

    const error = await api.get("/student/lessons/1").catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 423, message: "Lesson is locked", reason: "previous_lesson_incomplete" });
  });

  it("falls back to a generic message when the error body is not JSON", async () => {
    fetchMock.mockReturnValue(respond(500));

    const error = await api.get("/boom").catch((e: unknown) => e);

    expect(error).toMatchObject({ status: 500, message: "Request to /boom failed", reason: null });
  });
});
