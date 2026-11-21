import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { EmptyState, ErrorState, LoadingState } from "./RequestState";

describe("RequestState", () => {
  it("announces loading politely", () => {
    render(<LoadingState label="Loading courses…" />);

    expect(screen.getByRole("status")).toHaveTextContent("Loading courses…");
  });

  it("announces errors as alerts", () => {
    render(<ErrorState message="Something went wrong." />);

    expect(screen.getByRole("alert")).toHaveTextContent("Something went wrong.");
  });

  it("shows an empty message", () => {
    render(<EmptyState>No courses yet.</EmptyState>);

    expect(screen.getByText("No courses yet.")).toBeInTheDocument();
  });
});
