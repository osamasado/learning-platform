import { useLocation } from "react-router-dom";

/** Shown when a page navigates away, so tests can assert where it went. */
export function Elsewhere() {
  const { pathname } = useLocation();
  return <p>Elsewhere: {pathname}</p>;
}
