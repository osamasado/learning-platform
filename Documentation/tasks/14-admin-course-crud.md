# Task 14: Admin CRUD for courses (issue #35)

## What was done

- `AdminCourseController` (`/api/v1/admin/courses`) — list (all statuses, unlike the public catalog's
  published-only view), get, create, update, delete. Enforced to `ROLE_ADMIN` by #26's existing
  `/admin/**` route rule.
- No new migration needed: `courses`/`course_translations` already existed from the Phase 7 demo
  slice (#1/#8) — only the public, read-only, published-only `CourseController` existed on top of
  them. This issue adds the admin-facing write path.
- Create/update take the full set of translations as one request and replace them wholesale on
  update (clear + re-add, not a diff) — simpler than per-locale endpoints, and courses have at most a
  handful of locales.
- Delete only succeeds for `draft` courses; a `published` course must be set back to `draft` first.
  Per CLAUDE.md §6's restrict-or-soft-delete rule for business records — a published course may
  already be visible in the public catalog, so hard-deleting it outright isn't appropriate, while a
  still-unpublished draft has no such exposure.

## Known limitations

- Update replaces the entire translation set per request; there's no way to patch a single locale
  without resending all of them. Acceptable at today's scale (3 locales max).
- No pagination on `listCourses` — same reasoning as #34's `listUsers`.

## Verification performed

- `./mvnw test` — 87/87 pass (7 new in `AdminCourseControllerTest`):
  - Create persists a draft course with its translation.
  - Duplicate slug and invalid slug format (`Not A Valid Slug`) are rejected with `400`.
  - Get/list include draft courses (unlike the public catalog).
  - Update replaces both scalar fields and the translation set.
  - Deleting a draft course succeeds; deleting a published one (`german-a1`, from the seed data) is
    rejected with `400`.
  - A non-admin role hitting `/admin/courses` gets `403`.
- Caught and fixed a bug during this work: creating translations via `Stream.toList()` returns an
  **immutable** list; `AdminCourseService.updateCourse`'s `course.getTranslations().clear()` on that
  list threw `UnsupportedOperationException` through Hibernate's `PersistentBag.clear()`. Fixed by
  collecting into an explicit `ArrayList` instead - caught by `updateCourseReplacesTranslationsAndFields`
  before merge, not after.

## Recommended next task

#36 (teacher-course assignment) and #37 (enrollment lifecycle) both now have both of their
dependencies (#34, #35) done and can proceed in either order. #38 (invitation flow) is also unblocked
and independent of both.
