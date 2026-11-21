import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { ProgressBar } from "./ProgressBar";

describe("ProgressBar", () => {
  it("exposes the percentage to assistive technology and shows it as text", () => {
    render(<ProgressBar percent={40} label="Progress in German A1" />);

    const bar = screen.getByRole("progressbar", { name: "Progress in German A1" });
    expect(bar).toHaveAttribute("aria-valuenow", "40");
    expect(bar).toHaveAttribute("aria-valuemin", "0");
    expect(bar).toHaveAttribute("aria-valuemax", "100");
    expect(screen.getByText("40%")).toBeInTheDocument();
  });

  it("sizes the fill to the percentage", () => {
    const { container } = render(<ProgressBar percent={75} label="Progress" />);

    expect(container.querySelector(".progress__fill")).toHaveStyle({ width: "75%" });
  });
});
