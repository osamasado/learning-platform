import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { API_BASE_URL } from "../api/client";
import { studentApi } from "../api/student";
import { lessonContent } from "../test/studentFixtures";
import { LessonContentItem } from "./LessonContentItem";

vi.mock("../api/student", () => ({ studentApi: { signedMediaUrl: vi.fn() } }));

function setup(overrides: Parameters<typeof lessonContent>[0]) {
  render(
    <ul>
      <LessonContentItem content={lessonContent(overrides)} />
    </ul>,
  );
}

beforeEach(() => {
  vi.mocked(studentApi.signedMediaUrl).mockReset().mockResolvedValue({ url: "/media/m1?sig=abc", expiresAt: "later" });
});

describe("LessonContentItem", () => {
  it("renders text content as plain text, never as HTML", () => {
    setup({ bodyText: "<b>bold</b> text" });

    expect(screen.getByRole("heading", { name: "Intro" })).toBeInTheDocument();
    expect(screen.getByText("<b>bold</b> text")).toBeInTheDocument();
    expect(document.querySelector("b")).toBeNull();
  });

  it("opens a safe link in a new tab without leaking the opener", () => {
    setup({ contentType: "link", resourceUrl: "https://example.com/doc" });

    const link = screen.getByRole("link", { name: "Open Intro" });
    expect(link).toHaveAttribute("href", "https://example.com/doc");
    expect(link).toHaveAttribute("target", "_blank");
    expect(link).toHaveAttribute("rel", "noopener noreferrer");
  });

  it("refuses to render a link with an unsafe scheme", () => {
    setup({ contentType: "link", resourceUrl: "javascript:alert(1)" });

    expect(screen.queryByRole("link")).not.toBeInTheDocument();
    expect(screen.getByText("This link is not available.")).toBeInTheDocument();
  });

  it("plays an uploaded video from a signed URL", async () => {
    setup({ contentType: "video", mediaAssetId: "m1", title: "Lesson video" });

    expect(screen.getByRole("status")).toHaveTextContent("Loading Lesson video…");
    const video = await screen.findByLabelText("Lesson video");
    expect(video.tagName).toBe("VIDEO");
    expect(video).toHaveAttribute("src", `${API_BASE_URL}/media/m1?sig=abc`);
    expect(studentApi.signedMediaUrl).toHaveBeenCalledWith("m1");
  });

  it("plays uploaded audio", async () => {
    setup({ contentType: "audio", mediaAssetId: "m1", title: "Pronunciation" });

    expect((await screen.findByLabelText("Pronunciation")).tagName).toBe("AUDIO");
  });

  it("offers other uploaded files as a download", async () => {
    setup({ contentType: "document", mediaAssetId: "m1", title: "Worksheet" });

    const link = await screen.findByRole("link", { name: "Download Worksheet" });
    expect(link).toHaveAttribute("href", `${API_BASE_URL}/media/m1?sig=abc`);
    expect(link).toHaveAttribute("download");
  });

  it("shows an error when the signed URL cannot be obtained", async () => {
    vi.mocked(studentApi.signedMediaUrl).mockRejectedValue(new Error("expired"));
    setup({ contentType: "document", mediaAssetId: "m1" });

    expect(await screen.findByRole("alert")).toBeInTheDocument();
  });
});
