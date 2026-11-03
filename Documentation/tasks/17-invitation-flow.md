# Task 17: Invitation flow for admin-created accounts (issue #38)

## What was done

- `AdminUserService.createUser` now calls `ActivationService.issueToken(...)` (built in #23) right
  after persisting the new account, so a `pending` account created by an admin is immediately
  activatable rather than stuck with no way to become usable.
- `POST /api/v1/admin/users` now returns `CreatedUserDto { user, activationToken }` instead of the
  plain `AdminUserDto` — the raw plaintext activation token is handed back to the admin directly in
  the creation response, clearly as a **temporary stand-in for email delivery** (Phase 8, no SMTP
  credentials yet per CLAUDE.md §11.8). Only the create response carries this field; list/get/update
  responses are unchanged (`AdminUserDto`, no token).
- No frontend activation page exists yet (#39, admin/teacher UI foundations, not built), so there is
  no real URL to build a clickable "activation link" from — surfacing a constructed link today would
  mean inventing a frontend route that doesn't exist. The response surfaces the raw token only; an
  admin (or, once #39 exists, the UI) combines it with `POST /api/v1/auth/activate` themselves. This
  narrows the issue's "link/token" ask to just the token, which is what's actually buildable right
  now.

## Verification performed

- `./mvnw test` — 101/101 pass (1 new in `AdminUserControllerTest`, plus the existing create test
  updated for the new nested response shape):
  - Create response includes a string `activationToken` alongside the nested `user` object.
  - The returned token actually activates the account end to end: `POST /api/v1/admin/users` →
    `POST /api/v1/auth/activate {token}` → `204`, and the user's status is `active` afterward.

## Known limitations

- Still no email delivery (Phase 8) — the admin must relay the token to the new user by some other
  channel for now.
- No frontend activation UI yet; the token is unusable without manually calling
  `POST /api/v1/auth/activate` until #39 builds a page for it.

## Recommended next task

Phase 3 is now functionally complete except #39 (admin and teacher UI foundations), which depends on
#34-#38 all existing in usable form — they now do. #39 is the natural next step, or Phase 4
(scheduling and content) can start if the UI is deferred further.
