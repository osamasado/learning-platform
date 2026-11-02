# Task 8: Login and logout endpoints (issue #22)

## What was done

- `POST /api/v1/auth/login` and `POST /api/v1/auth/logout` (`AuthController`), built on top of #21's
  `SecurityConfig`/`User`/`PasswordEncoder` foundation.
- Session is established/torn down **manually** in the controller rather than via Spring Security's
  `formLogin`/`logout` filters (disabled in `SecurityConfig`): this is a JSON API, not an HTML login
  form, so the controller calls `AuthenticationManager.authenticate(...)` directly, then saves the
  resulting `SecurityContext` via the same `SecurityContextRepository` bean the filter chain reads it
  back with (`HttpSessionSecurityContextRepository`, exposed as a bean in `SecurityConfig` for exactly
  this reason). Logout uses `SecurityContextLogoutHandler` to invalidate the session.
- `AuthenticationManager` is exposed as a bean (`AuthenticationConfiguration.getAuthenticationManager()`)
  so the controller can inject it — not available by default without this.
- **Rate limiting** (`LoginRateLimiter`): an in-memory, per-email fixed-window limiter (5 attempts per
  minute) — deliberately keyed by **email**, not source IP, so brute-forcing one account is blunted
  regardless of how many IPs an attacker spreads attempts across. Single-instance only; a
  horizontally-scaled deployment would need a shared store (e.g. Redis) instead — documented as a
  known limitation, not implemented, since this project runs as one instance.
- **Error responses** (RFC 7807 `ProblemDetail`, added to the existing `ApiExceptionHandler`):
  - Wrong password or unknown email → **401**, identical message either way (`"Invalid email or
    password."`) so a failed login can't be used to enumerate which emails have accounts.
  - Pending (not yet activated) account → **403** `"Account pending activation"` — correct password
    required to see this, so it doesn't leak account existence the way the 401 case is designed not
    to.
  - Suspended account → **403** `"Account suspended"`, same reasoning.
  - Rate-limited → **429** `"Too many attempts"`.
  - These are distinct from #21's filter-chain-level 401 (`ProblemDetailAuthenticationEntryPoint`):
    `AuthenticationManager.authenticate()` is called *inside* the controller, after the
    `DispatcherServlet` has already routed the request, so these exceptions reach the normal
    `@RestControllerAdvice` — unlike the filter-chain case, which never does.
- Login/logout are **not** CSRF-exempt (only `/api/v1/public/**` is, per #21) — the CSRF cookie is set
  on any response regardless of auth state, so the frontend already has a valid token before the user
  ever logs in.

## The BouncyCastle gap this surfaced

Nothing in #21 actually called `PasswordEncoder.encode()`/`.matches()` for real (the security tests
there only checked anonymous-request behavior against the filter chain) — so a real gap went
undetected: Spring Security's `Argon2PasswordEncoder` delegates to BouncyCastle's Argon2
implementation at runtime, and `bcprov-jdk18on` was never added as a dependency. The first real
`encode()` call in this issue's tests failed immediately with
`NoClassDefFoundError: org/bouncycastle/crypto/params/Argon2Parameters$Builder`. Added
`org.bouncycastle:bcprov-jdk18on:1.80` to `backend/pom.xml` to fix it — a good reminder that "the
bean compiles and wires up" isn't the same as "the code path was ever executed."

## Verification performed

- `./mvnw test` — 45/45 pass (8 new in `AuthControllerTest`, all pre-existing tests unaffected):
  - Correct credentials → `204`, and the resulting session is genuinely authenticated (a follow-up
    request to a protected route gets `404`, not `401`).
  - Wrong password and unknown email both → `401` with the identical `ProblemDetail` body.
  - Pending account (correct password) → `403` "Account pending activation".
  - Suspended account (correct password) → `403` "Account suspended".
  - 5 failed attempts for one email, then a 6th (even with the *correct* password) → `429`.
  - Login without a CSRF token → `403` (proves CSRF still applies to `/api/v1/auth/**`, unlike the
    exempted `/api/v1/public/**`).
  - Logout invalidates the session — a follow-up request to a protected route after logout gets
    `401` again.

## Known limitations

- Rate limiting is in-memory/single-instance only (see above) — fine for this deployment, not for a
  horizontally-scaled one.
- No account lockout after repeated failures beyond the rolling rate limit (i.e., no permanent lock
  requiring admin/support intervention) — not asked for by CLAUDE.md §7, which only calls for
  rate-limiting.
- No seed/admin account exists yet, so there's currently no way to actually log in against a real
  deployment — only via a user inserted directly (as the tests do). Issue #23 (activation) will need
  to decide how the very first admin account gets created.

## Recommended next task

Issue #25 (`GET /api/v1/me`) is the natural next step — it's what a frontend would call right after
login to find out who's now signed in, and is a small, self-contained slice on top of this session
mechanism. Issues #23 (activation) and #24 (password reset) are otherwise independent of each other
and can be done in either order.
