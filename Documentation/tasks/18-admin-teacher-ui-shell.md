# Task 18: Admin and teacher UI foundations (issue #39)

## What was done

### Frontend shell
- **Auth infrastructure**: `AuthContext`/`AuthProvider` (fetches `/me` on mount to establish
  whether a session cookie is already valid; exposes `login`/`logout`), `ProtectedRoute`
  (redirects to `/login` when unauthenticated, to `/` when the logged-in role doesn't match the
  route's `allowedRoles`), and a `LoginPage` matching the existing public-site form conventions
  (`RequestState`/`.form`/`.form-field` CSS classes, `FormEvent` + `FormData` submit pattern).
- **Admin dashboard shell** (`/admin`, role-gated to `admin`): nav (Dashboard/Users/Courses/
  Enrollments), an overview page with live counts, and three data tables (`AdminUsersPage`,
  `AdminCoursesPage`, `AdminEnrollmentsPage`) consuming the `/api/v1/admin/users`,
  `/admin/courses`, `/admin/enrollments` list endpoints built in #34/#35/#37, each with a filter
  control and loading/empty/error/success states per CLAUDE.md's Definition of Done.
- **Teacher dashboard shell** (`/teacher`, role-gated to `teacher`): nav and three placeholder
  sections (today's lessons, assigned courses, pending grading), each a deliberate, correct empty
  state - the issue explicitly scopes this to shell-only, since lesson/assignment data is Phase 4/5
  and there's no teacher-facing "my assigned courses" endpoint yet (only #36's admin-facing
  assignment routes).
- **Light/dark theme**: a `useTheme` hook that toggles the `data-theme` attribute already wired up
  in `index.css` (from the public-site build) and persists the choice in `localStorage`; a toggle
  button in both the admin and teacher headers.
- **RTL**: `AuthContext` sets `document.documentElement.dir`/`lang` from the logged-in user's
  `locale` once known. The existing public-site CSS already uses logical properties
  (`margin-inline`, `border-block-end`, etc.), so this flips layout direction for free; no RTL
  toggle exists yet since no locale switcher exists anywhere in the app yet (consistent with the
  public-site's existing English-only state, issue #8).
- CRUD forms for these admin resources are explicitly out of scope here (the issue asks for shell
  with "tables, filters, forms layout *priority*", not full CRUD UI) - these are read-only tables
  for now.

### Backend fixes (found via manual browser testing, not part of the original issue scope but
required to make the shell actually work)

Building the shell and testing it against a real running backend in Chrome (rather than just
`npm run build`) surfaced three real, previously-dormant bugs in the Phase 2 `SecurityConfig`/
`CorsConfig` - dormant because every prior phase's tests exercise the API via MockMvc/curl
directly, never through an actual browser enforcing CORS and reading/writing cookies:

1. **Missing CORS on rejected responses.** `CorsConfig` only registered CORS via
   `WebMvcConfigurer.addCorsMappings`, which is MVC/`DispatcherServlet`-level - never reached when
   Spring Security's `AuthorizationFilter` rejects a request first (i.e. every 401/403, which is
   most of what an unauthenticated page load generates). Fixed by exposing a
   `CorsConfigurationSource` bean instead and wiring it into the Security filter chain via
   `.cors(cors -> cors.configurationSource(...))`, so CORS headers show up on every response,
   success or not.
2. **CORS preflight (`OPTIONS`) rejected with 401.** Even with CORS wired into the filter chain,
   Spring Security doesn't automatically exempt preflight requests from `authorizeHttpRequests`
   rules - they still need to pass authentication/authorization like any other request, which an
   anonymous preflight never can. Fixed by adding
   `.requestMatchers(CorsUtils::isPreFlightRequest).permitAll()` ahead of the other rules. Without
   this, the browser discards the real request entirely once its preflight fails.
3. **CSRF cookie never actually set.** Spring Security's CSRF token is resolved lazily (deferred),
   and nothing in the existing API surface ever triggered that resolution - a plain GET to `/me`
   doesn't touch the `CsrfToken`, so the `XSRF-TOKEN` cookie the SPA needs to read and echo back
   never got written. Fixed by adding `GET /api/v1/auth/csrf`, which takes `CsrfToken` as a
   controller parameter and calls `.getToken()` on it specifically to force that resolution (merely
   injecting the parameter isn't enough - a getter must actually be called on the deferred
   wrapper). The frontend calls this once on `AuthProvider` mount, before its first `/me` call.
4. **XOR-masked tokens incompatible with the cookie-echo pattern.** Even once the cookie was being
   set, logging in still failed with 403: Spring Security's *default* `CsrfTokenRequestHandler`
   (`XorCsrfTokenRequestAttributeHandler`) BREACH-masks the token value it hands out, which is
   meant for a server-rendered hidden form field, not a value a browser reads from `document.cookie`
   and sends back verbatim as a header. Fixed by configuring the plain
   `CsrfTokenRequestAttributeHandler` instead, so the cookie's literal value and the expected
   `X-XSRF-TOKEN` header value match exactly - this is the pattern Spring Security's own docs
   describe for SPA + cookie CSRF.

Each of these was root-caused and fixed in sequence by restarting the backend against the real
frontend in Chrome after each change, until the full login → admin dashboard flow worked end to
end with no console errors.

## Verification performed

- `./mvnw test` - 102/102 pass (1 new: `SecurityConfigTest.corsPreflightToAdminRouteIsPermittedWithCorsHeaders`,
  asserting an `OPTIONS` preflight to an admin route returns `200` with
  `Access-Control-Allow-Origin`/`Access-Control-Allow-Credentials` headers rather than `401`).
- `npm run lint` and `npm run build` (frontend) both pass, matching the "Frontend (lint + build)" CI
  job.
- **Manual end-to-end verification in Chrome** against the real dev backend (Docker Postgres +
  `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`) and `npm run dev`, using a throwaway
  admin account seeded directly into the dev database and removed afterward:
  - Login form submits, establishes a session, and redirects to `/admin`.
  - Admin dashboard shows live counts (users/courses/enrollments) from the real API.
  - `/admin/users`, `/admin/courses`, `/admin/enrollments` each render their table with real data;
    the enrollments page correctly shows its empty state (no enrollments exist yet).
  - Dark mode toggle works and persists across navigation.
  - Logout clears the session and `ProtectedRoute` redirects back to `/login`.
  - An unauthenticated request to `/teacher` redirects to `/login`, confirming the same
    `ProtectedRoute` role-gating logic that protects `/admin` also protects `/teacher`.
- The CSRF cookie/header round trip specifically (bug #3 and #4 above) is **not** covered by an
  automated MockMvc test - see the comment above
  `AuthControllerTest.csrfEndpointSetsTheXsrfCookie` for why: Spring Security Test's
  `.with(csrf())` fabricates its own default-named token independently of the app's actually
  configured repository/handler, which both can't reproduce the real cookie/header round trip and,
  empirically, left state that made a real `GET /auth/csrf` MockMvc call order-dependent and flaky
  within the same test class. This was instead verified directly against the running application,
  as described above.

## Known limitations

- Read-only admin tables only - no create/edit/delete forms yet (out of scope per the issue; a
  natural follow-up once the product needs it).
- No Arabic/German translations - the shell is English-only, consistent with the rest of the app
  (issue #8).
- No automated frontend tests - this repo has no frontend test framework configured yet (no
  Vitest/Jest, no existing `*.test.*` files anywhere in `frontend/src`); verification here is
  `lint`/`build`/manual browser testing only, matching how every other frontend page in this repo
  has been verified so far.
- Teacher dashboard is a pure shell (three empty states) - genuinely nothing to show yet until
  Phase 4 (lessons) and Phase 5 (assignments/grading) exist.

## Recommended next task

This completes Phase 3 (#34-#39 all done). Phase 4 (scheduling and content: lesson CRUD, calendar
views, cancellation/makeup workflows, Zoom adapter) is the next phase per CLAUDE.md §10.
