import type { ReactNode } from "react";

export function LoadingState({ label }: { label: string }) {
  return <p role="status">{label}</p>;
}

export function ErrorState({ message }: { message: string }) {
  return (
    <p role="alert" className="error-state">
      {message}
    </p>
  );
}

export function EmptyState({ children }: { children: ReactNode }) {
  return <p className="empty-state">{children}</p>;
}
