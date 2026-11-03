# Task 13: Admin CRUD for teacher and student profiles (issue #34)

## What was done

- `AdminUserController` (`/api/v1/admin/users`) — list (optionally filtered by `?role=`), get by id,
  create, update (`fullName`/`role`/`locale`), suspend, reactivate. All enforced to `ROLE_ADMIN` by
  #26's existing `/admin/**` route rule.
- `AdminTeacherController` (`/api/v1/admin/teachers`) and `AdminStudentController`
  (`/api/v1/admin/students`) — read-only, role-filtered convenience views over the same `users` table,
  per CLAUDE.md §6's separate route listing. No separate teacher/student profile table exists in the
  data model (only `users`, plus `course_teachers`/`enrollments` still to come in #36/#37), so "CRUD
  teacher and student profiles" is CRUD on `User` rows filtered by `role`.
- `UserRepository.existsByEmail`/`findByRole` added to support this.
- Admin-created accounts start `PENDING` (existing `UserStatus`) with an unusable random password
  (`passwordEncoder.encode(UUID.randomUUID() + UUID.randomUUID())` — two random UUIDs, not a real
  secret anyone is meant to type in). Nothing in this issue hands the new user a way in yet.

## Why account creation doesn't issue an activation token

`ActivationService.issueToken(User)` already exists (#23) specifically anticipating this moment —
its own doc comment says as much. Wiring account creation to it, and to a way of actually getting the
token to the new user without email delivery (Phase 8, no SMTP credentials), is issue #38
(invitation flow), scoped separately on purpose rather than folded in here.

## Why suspend/reactivate instead of delete

CLAUDE.md §6's data rules say to restrict or soft-delete business records rather than hard-delete.
`UserStatus.SUSPENDED` already exists and already blocks login (`User.isAccountNonLocked()`, #21), so
reusing it as the "deactivate" action avoids inventing a second deleted/disabled flag. Reactivating a
still-`PENDING` account is rejected — reactivate means "un-suspend", not "skip activation" — distinct
from and not a substitute for the real activation flow (#23).

## Verification performed

- `./mvnw test` — 80/80 pass (7 new in `AdminUserControllerTest`: create persists a pending account
  with the given role; duplicate email and invalid role are rejected with `400`; get/list/update
  round-trip; reactivating a still-pending account is rejected while suspend-then-reactivate works;
  the `/admin/teachers`/`/admin/students` views each show only their role; a non-admin role hitting
  `/admin/users` gets `403`, reconfirming #26's route guard against this new controller).

## Known limitations

- Admin-created accounts have no way to actually log in yet — no activation token is issued, and even
  once activated, the random placeholder password is unknown to anyone. #38 closes this loop.
- No pagination on `listUsers` — fine at today's expected data volumes; worth revisiting once there
  are enough users for it to matter.

## Recommended next task

#35 (admin course CRUD) has no dependency on this issue and could go in parallel; #36 (teacher-course
assignment) and #37 (enrollment lifecycle) both need this issue's user accounts to assign/enroll, so
either #35 or #38 (closing the invitation loop on top of this issue) is the more natural next step.
