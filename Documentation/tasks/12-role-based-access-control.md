# Task 12: Role-based access control (issue #26)

## What was done

- `SecurityConfig` now enforces role on the three route groups CLAUDE.md §6 reserves for each role:
  `/api/v1/admin/**` requires `ROLE_ADMIN`, `/api/v1/teacher/**` requires `ROLE_TEACHER`,
  `/api/v1/student/**` requires `ROLE_STUDENT`. Anyone authenticated but with the wrong role gets a
  `403` (via the existing `ProblemDetailAccessDeniedHandler`); anyone unauthenticated still gets a
  `401` first, since the route-group rules only apply once a principal exists.
- `@EnableMethodSecurity` added to `SecurityConfig` so Phase 3+ controllers/services can add
  `@PreAuthorize` checks directly on methods once there's a real resource to check ownership against.

## Why ownership/assignment checks aren't implemented yet

CLAUDE.md §6/§7 and issue #26 both call for "every teacher endpoint verifies assignment to the
relevant course" and "every student endpoint verifies ownership and active enrollment" — but those
checks need `course_teachers` and `enrollments` rows to check against, and neither table nor any
teacher/student/admin controller exists yet (Phase 3, not started). Route-group role checks are the
slice of #26 that's actually implementable today; per-resource ownership checks belong on the Phase 3+
endpoints themselves via `@PreAuthorize`, using the method security now enabled here.

## Verification performed

- `./mvnw test` — 73/73 pass (8 new tests in `SecurityConfigTest`: each of the three role-restricted
  route groups rejects the two wrong roles with `403` and lets the matching role through to a `404` on
  a route nothing maps to yet — same "not a 403/401, just hitting a route nothing maps to" pattern
  already used elsewhere in this test class).
- Fixed one pre-existing test (`AuthControllerTest.loginWithCorrectCredentialsEstablishesSession`)
  that asserted a generic authenticated student could reach `/api/v1/admin/does-not-exist-yet` with a
  `404` — correctly now a `403` under the new role check, so the test was pointed at a route outside
  any role-restricted group instead, which is what it was actually trying to prove (that an
  authenticated session clears the auth guard).

## Known limitations

- No admin/teacher/student controllers exist yet, so these route rules are currently unreachable in
  practice — this is groundwork for Phase 3+, verified only via placeholder "route nothing maps to
  yet" requests.
- Teacher-course assignment and student-enrollment ownership checks are deferred to Phase 3, once
  `course_teachers`/`enrollments` exist.

## Recommended next task

Issue #27 (security tests) depends on #26, now done. With no admin/teacher/student endpoints to test
ownership against yet, #27's remaining scope is proving the things CLAUDE.md §9 already asks for that
*are* testable now (anonymous users cannot access private APIs, cross-role access is blocked) — much
of which this issue's `SecurityConfigTest` additions already cover. Worth checking with the user
whether #27 should be closed as covered, or Phase 2 should be considered complete and Phase 3
(courses/teachers/students/enrollment) started instead.
