# Task 15: Assign teachers to courses (issue #36)

## What was done

- `course_teachers` table (`V8__create_course_teachers.sql`) — surrogate UUID PK + unique
  `(course_id, teacher_id)`, matching the `course_translations` convention already used in this
  codebase rather than a composite PK. Cascading delete on both FKs: an assignment row has no
  independent historical value once its course or teacher is gone, per CLAUDE.md §5.
- `/api/v1/admin/courses/{courseId}/teachers` — list assigned teachers, assign (`POST` with
  `{teacherId}`), unassign (`DELETE /{teacherId}`). Enforced to `ROLE_ADMIN` by #26's existing
  `/admin/**` rule.
- Assigning validates the target user actually has `role=teacher` (`400` otherwise) and rejects a
  duplicate assignment (`400`) rather than silently no-op'ing, matching #34/#35's existing
  duplicate-handling convention.
- `CourseTeacherRepository.existsByTeacherIdAndCourseId` — not used by anything yet, but this is
  specifically the lookup Phase 4+ `/teacher/**` endpoints will need for their `@PreAuthorize`
  ownership checks (CLAUDE.md §6: "every teacher endpoint must verify assignment to the relevant
  course"), now that the data to check against exists.

## Verification performed

- `./mvnw test` — 92/92 pass (5 new in `TeacherAssignmentControllerTest`):
  - Assign → list → unassign round-trips correctly.
  - Assigning a non-teacher-role user is rejected with `400`.
  - Assigning the same teacher twice is rejected with `400`.
  - Assigning to an unknown course returns `404`.
  - A non-admin role is rejected with `403`.

## Known limitations

- No endpoint yet to list "courses this teacher is assigned to" from the teacher's own side — not
  needed until a `/teacher/**` endpoint exists to ask that question (Phase 4+).

## Recommended next task

#37 (enrollment lifecycle) is the remaining Phase 3 data-model issue; #38 (invitation flow) is
independent of both and can go in either order.
