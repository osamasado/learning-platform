# Task 7: Replace permissive SecurityConfig with a real authentication foundation (issue #21)

## Why this is its own issue

Phase 2 (CLAUDE.md §10) needs login/logout, activation, password reset, `/me`, and role/ownership
checks — but none of that has anywhere to attach to yet: there was no `User` entity, no password
encoder, and no `SecurityFilterChain` at all (every route was implicitly open). This issue builds
that foundation; #22-#27 build the actual auth features on top of it.

## What was done

- **`users` table** (`V5__create_users.sql`): UUID primary key, unique email, `password_hash`,
  `full_name`, `role` (`admin`/`teacher`/`student`, check-constrained), `status`
  (`pending`/`active`/`suspended`, check-constrained), `locale`, timestamps, and an optimistic-locking
  `version` column per CLAUDE.md's database rules.
- **`User`** (`security/User.java`) implements Spring Security's `UserDetails` directly:
  - `isEnabled()` is `status == active` — a `pending` account (not yet activated, issue #23) cannot
    authenticate yet.
  - `isAccountNonLocked()` is `status != suspended`.
  - Role is exposed as a single `ROLE_<ROLE>` authority (`Role`/`UserStatus` are plain string
    constants, matching the existing `TrialBookingStatus`-style convention rather than JPA enums).
- **`DatabaseUserDetailsService`** loads a `User` by email for Spring Security's
  `DaoAuthenticationProvider`.
- **`SecurityConfig`**:
  - Deny-by-default: `/api/v1/public/**`, `/api/v1/auth/**`, and `/actuator/health` stay open;
    everything else requires an authenticated session.
  - Session-cookie based (not bearer tokens), `SessionCreationPolicy.IF_REQUIRED`;
    `server.servlet.session.cookie.same-site=lax` added to `application.properties` (`HttpOnly` is
    already the servlet container default; `Secure` is left to Spring Boot's automatic HTTPS
    detection).
  - CSRF is **on** by default (`CookieCsrfTokenRepository`, double-submit cookie — works pre-login
    too, since the token cookie is set on any response, not tied to a server-side session) but
    **exempted for `/api/v1/public/**`**: those endpoints are anonymous lead-capture forms with no
    session cookie to protect, so CSRF doesn't apply to them and enforcing it would have broken the
    already-shipped trial-booking/contact forms.
  - `formLogin`/`httpBasic` disabled — login itself is a custom JSON endpoint, issue #22.
  - 401/403 responses are RFC 7807 `ProblemDetail`, written by
    `ProblemDetailAuthenticationEntryPoint`/`ProblemDetailAccessDeniedHandler`. These can't just be
    `@ExceptionHandler`s on the existing `ApiExceptionHandler`: Spring Security's filter chain runs
    *before* the `DispatcherServlet`, so `@RestControllerAdvice` never sees authentication/
    authorization exceptions — they're handled at the filter level instead.
  - `PasswordEncoder` bean: `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()` (Argon2id, per
    CLAUDE.md §7's "Argon2id or BCrypt with an appropriate work factor").
- **`CorsConfig`**: broadened from `/api/v1/public/**` only to all of `/api/v1/**`, with
  `allowCredentials(true)` — authenticated routes need the session cookie carried cross-origin
  (frontend on `:5173`, backend on `:8080`), which the old public-only, no-credentials mapping didn't
  allow for.
- `spring-boot-starter-security` added to `backend/pom.xml` (plus `spring-security-test` for tests).

## Why Jackson imports are `tools.jackson.databind.*`, not `com.fasterxml.jackson.databind.*`

Spring Boot 4 ships Jackson 3, which renamed its core packages from `com.fasterxml.jackson.*` to
`tools.jackson.*` (annotations stayed under `com.fasterxml.jackson.annotation` for compatibility).
`ProblemDetailAuthenticationEntryPoint`/`ProblemDetailAccessDeniedHandler` write JSON directly with
an injected `tools.jackson.databind.ObjectMapper` — easy to get wrong by habit from Jackson 2.

## Verification performed

- `./mvnw test` — 30/30 pass (all pre-existing tests unaffected; 5 new tests in
  `SecurityConfigTest`):
  - Public catalog endpoint and `/actuator/health` stay accessible anonymously.
  - An anonymous request to a (not-yet-built) protected path gets `401` with the
    `ProblemDetail` shape (`title: "Authentication required"`).
  - A `POST` to `/api/v1/public/contact` without a CSRF token is **not** rejected by CSRF (still
    works for anonymous visitors).
  - A `POST` outside `/api/v1/public/**` without a CSRF token **is** rejected with `403`.
- Full existing suite (article/course/contact/trial controller + service + repository tests) still
  passes unchanged — confirms the new `SecurityConfig` doesn't accidentally lock down the
  already-shipped public demo.

## Known limitations

- No actual login/logout/activation/reset endpoints yet (#22-#24) — there's no way to create a
  session yet, so this can only be verified via anonymous-request behavior and unit-level checks.
- No seed/admin user exists yet; `#22` will need to decide how the first admin account gets created
  (manual SQL insert vs. a dedicated bootstrap mechanism).
- Frontend doesn't send the `XSRF-TOKEN` cookie back as a header yet — needed once any authenticated
  POST/PATCH/PUT/DELETE exists (Phase 2+), not needed for the current public-only frontend.

## Recommended next task

Issue #22 (login/logout endpoints): wire `AuthenticationManager` + the `PasswordEncoder`/
`DatabaseUserDetailsService` from this issue into `POST /api/v1/auth/login` and
`POST /api/v1/auth/logout`, establishing the actual session this config now protects.
