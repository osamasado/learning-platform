# Task 10: Account activation (issue #23)

## What was done

- `activation_tokens` table (`V6__create_activation_tokens.sql`): one row per issued token, tied to a
  user, storing only a SHA-256 **hash** of the token (not the plaintext — same reasoning as
  passwords, a stolen DB row shouldn't be directly usable), with `expires_at` and a nullable
  `used_at` (single-use: set the first time it's redeemed, after which the same token is treated as
  invalid).
- `ActivationService`:
  - `issueToken(User user)` — generates a 256-bit random token (`SecureRandom` + URL-safe base64),
    persists its hash with a 24-hour expiry, and returns the **plaintext** token to the caller.
  - `activate(String token)` — looks up the token by hash, rejects it (generic `InvalidRequestException`
    → 400, no detail about *why* it failed) if missing, already used, or expired; otherwise marks it
    used and flips the user's `status` from `pending` to `active`.
  - Token hashing uses plain SHA-256, not Argon2id: tokens are already high-entropy random values
    (unlike user-chosen passwords), so a fast hash is the right tool — it only needs to stop a leaked
    DB row from being used directly, not resist low-entropy guessing.
- `POST /api/v1/auth/activate` (`AuthController`) — takes `{"token": "..."}`, calls
  `ActivationService.activate(...)`, returns `204`.

## Why `issueToken` has no caller yet

Nothing in the codebase creates teacher/student accounts yet — that's Phase 3 (issue #7 and friends),
not built. The issue's own scope ("activation token generation... on admin-created teacher/student
accounts") means token *issuance* is meant to be triggered by that future account-creation flow, not
by this issue. This PR builds the token model and the verification (`/activate`) side so that future
flow has something to call into; `issueToken` is exercised directly by this issue's own tests in the
meantime, standing in for the account-creation code that doesn't exist yet.

No email delivery exists either (Phase 8, no SMTP credentials) — same TODO pattern already used for
trial bookings/contact messages (`Documentation/tasks/*`): whatever eventually calls `issueToken` is
responsible for getting the plaintext token to the user by some other means for now.

## Verification performed

- `./mvnw test` — 56/56 pass (4 new in `ActivationServiceTest`, 2 new in `AuthControllerTest`, all
  pre-existing tests unaffected):
  - Valid token moves a `pending` user to `active`.
  - Unknown token → rejected.
  - Expired token → rejected (constructed directly via the repository with a past `expires_at`,
    since `issueToken`'s 24-hour window can't be fast-forwarded in a test).
  - Already-used token → rejected on the second attempt.
  - End-to-end through the HTTP layer: activate a pending account, then log in with it successfully;
    an invalid token via the HTTP endpoint returns `400`.

## Known limitations

- No way to *issue* a real activation token outside of tests yet — depends on Phase 3's
  account-creation flow (or a future self-service signup flow) to actually call `issueToken`.
- No resend-activation-link endpoint — not asked for by the issue; can be added later if needed.
- No email delivery (see above) — Phase 8.

## Recommended next task

Issue #24 (password reset) is independent of this and a natural next pick — it follows the same
token-model shape (random token, hashed at rest, single-use, time-limited) this issue established,
just for a different purpose.
