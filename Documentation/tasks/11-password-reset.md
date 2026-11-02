# Task 11: Password reset (issue #24)

## What was done

- `password_reset_tokens` table (`V7__create_password_reset_tokens.sql`) — same shape as #23's
  `activation_tokens` (hashed token, `expires_at`, nullable `used_at`), but a shorter 1-hour validity
  window (vs. activation's 24 hours — a reset is a more time-sensitive, higher-stakes action than
  activating a new account).
- `POST /api/v1/auth/password/forgot` — rate-limited per email (`PasswordResetRateLimiter`, same
  5/minute shape as login's limiter, but a **separate bucket**: sharing one with `LoginRateLimiter`
  would mean a user who mistypes their password a few times is then also blocked from requesting a
  reset right when they'd want to). Always returns `204` — **identical** whether or not the email
  belongs to a real account, so the response itself can't be used to enumerate which emails have
  accounts (CLAUDE.md §7).
- `POST /api/v1/auth/password/reset` — takes `{token, newPassword}` (new password minimum 8
  characters), verifies the token the same way #23's activation does (missing/expired/already-used →
  generic `400`), then re-encodes and saves the new password hash.
- **Refactored** `ActivationService`'s token generation/hashing into a new shared `SecureTokens`
  utility, since `PasswordResetService` needed the exact same logic — this is genuine duplication
  (identical code, not just superficially similar), unlike the deliberately-separate rate limiters
  above.

## Why `PasswordResetService.requestReset` returns the token at all

`AuthController`'s `/password/forgot` endpoint **ignores** the return value and always sends the same
`204` — the token is never exposed through the HTTP response. It returns the plaintext token purely
so tests can exercise the full issue-then-redeem flow directly (the same reasoning #23's
`issueToken()` already established, since nothing production-side calls these methods yet either —
no email delivery exists, Phase 8, no SMTP credentials).

## Verification performed

- `./mvnw test` — 67/67 pass (6 new in `PasswordResetServiceTest`, 6 new in `AuthControllerTest`, all
  pre-existing tests — including #23's `ActivationServiceTest`, unaffected by the `SecureTokens`
  refactor — still pass):
  - Unknown email → `requestReset` returns `null`, no token row created.
  - Known email → a token is issued.
  - Valid token → password hash changes; old password no longer matches, new one does.
  - Unknown/expired/already-used token → rejected.
  - HTTP-level: `/password/forgot` returns the identical `204` for a known vs. unknown email; 5
    requests then a 6th → `429`; a full reset-then-login-with-new-password flow succeeds end to end,
    and the *old* password no longer works afterward; an invalid token or too-short new password via
    HTTP → `400`.

## Known limitations

- Same as #23: no email delivery (Phase 8) — whatever eventually calls `requestReset` in a way a real
  user can trigger is responsible for sending the token by some other means for now. Right now
  nothing does — `requestReset` is reachable only through `/password/forgot`, which deliberately
  doesn't return the token.
- No "all other sessions logged out on password reset" behavior — not asked for by CLAUDE.md §7 for
  this issue; worth considering once there's a reason to expect concurrent sessions are common.

## Recommended next task

Issues #26 (RBAC) and #27 (security tests) are what's left in Phase 2. #26 is the one issue #7 (CMS
admin) is blocked on, so it's worth prioritizing once there's an actual reason to build admin/teacher/
student routes; #27 depends on #26 being done first.
