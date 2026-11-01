# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

> **Note:** This document is a fragment of a larger product requirements spec — it begins mid-section (database tables) with sections 1–5 (project overview, tech stack, data model introduction) missing from the source material. It was cleaned up from formatting artifacts (stray HTML entities, empty code fences, and pasted chat UI text) but no missing content was reconstructed or invented.

---

#### `course_translations`

- Course ID
- Locale
- Localized title and description

#### `course_teachers`

- Course ID
- Teacher ID

#### `enrollments`

- Course ID
- Student ID
- Enrollment status
- Enrollment and activation timestamps

### Learning Tables

#### `lessons`

- Course ID
- Title and description
- Sequence number
- Schedule
- Meeting URL
- Status
- Availability mode
- Replaced lesson reference

#### `lesson_contents`

- Lesson ID
- Content type
- Title
- Text or resource URL
- Sort order

#### `lesson_progress`

- Enrollment ID
- Lesson ID
- Progress status
- Opened and completed timestamps

#### `assignments`

- Lesson ID
- Title and instructions
- Due date
- Maximum score
- Multiple-attempt policy
- Required-to-unlock flag

#### `questions`

- Assignment ID
- Question type
- Prompt
- Points
- Sort order
- Answer key
- Auto-grading flag

#### `question_options`

- Question ID
- Option text
- Sort order
- Correctness

#### `assignment_attempts`

- Assignment ID
- Enrollment ID
- Attempt number
- Status
- Start/submission timestamps
- Duration
- Score
- Feedback
- Grader

#### `answers`

- Attempt ID
- Question ID
- Text response
- Selected options
- Uploaded resource
- Correctness
- Score
- Teacher feedback

### Payment Tables

#### `payments`

- Enrollment ID
- Provider
- Provider payment ID
- Amount and currency
- Status
- Checkout URL
- Created and paid timestamps

#### `payment_events`

- Payment ID
- Provider event ID
- Event type
- Provider payload
- Received timestamp

### Public and Operational Tables

- `trial_bookings`
- `articles`
- `article_translations`
- `media_assets`
- `notifications`

Add audit tables for sensitive changes.

### Database Rules

- UUID primary keys.
- Foreign keys, unique constraints, and check constraints.
- Index common queries:
  - Course status
  - Teacher-course assignments
  - Student enrollments
  - Lesson schedules
  - Lesson progress
  - Assignment attempts
  - Pending notifications
  - Published articles
- Use cascading deletes only for dependent records without independent historical value.
- Restrict or soft-delete business records.
- Add timestamps and optimistic locking where appropriate.
- Store money as `NUMERIC(12,2)` plus ISO currency.
- Store file bytes in object storage and metadata in PostgreSQL.
- Use JSONB only for provider payloads or flexible answer keys.

---

## 6. REST API

Use prefix `/api/v1`.

Return DTOs, validate requests, and use RFC 7807 Problem Details or an equivalent documented error format.

### Public API

```
GET  /public/courses
GET  /public/courses/{slug}
GET  /public/articles
GET  /public/articles/{slug}
POST /public/trial-bookings
POST /public/contact
```

### Authentication and Account

```
POST /auth/login
POST /auth/logout
POST /auth/activate
POST /auth/password/forgot
POST /auth/password/reset
GET  /me
PATCH /me/preferences
```

Use secure HttpOnly SameSite cookies and configure CSRF protection correctly.

### Admin API

```
/admin/users
/admin/teachers
/admin/students
/admin/courses
/admin/enrollments
/admin/lessons
/admin/assignments
/admin/payments
/admin/trial-bookings
/admin/articles
/admin/reports
```

### Teacher API

```
/teacher/courses
/teacher/courses/{courseId}/students
/teacher/courses/{courseId}/lessons
/teacher/lessons/{lessonId}/content
/teacher/lessons/{lessonId}/assignments
/teacher/assignments/{assignmentId}/submissions
/teacher/attempts/{attemptId}/grade
```

Every teacher endpoint must verify assignment to the relevant course.

### Student API

```
/student/courses
/student/courses/{courseId}/progress
/student/lessons/{lessonId}
/student/lessons/{lessonId}/complete
/student/assignments/{assignmentId}/attempts
/student/attempts/{attemptId}/answers
/student/attempts/{attemptId}/submit
/student/payments
```

Every student endpoint must verify ownership and active enrollment.

---

## 7. Security and Privacy

- Replace permissive security configuration before implementing protected features.
- Use Argon2id or BCrypt with an appropriate work factor.
- Enforce least privilege and resource ownership in backend services.
- Validate all inputs.
- Use parameterized persistence.
- Configure CORS narrowly.
- Enable CSRF protection for cookie-authenticated requests.
- Rate-limit login, password reset, contact, booking, and uploads.
- Protect private media with authorization and short-lived signed URLs.
- Store secrets in environment variables or a secret manager.
- Audit role changes, payments/refunds, grades, enrollment changes, and lesson cancellations.
- Minimize personal data about minors.
- Define data retention, export, deletion, and anonymization workflows.
- Obtain legal review for GDPR and German/EU requirements.

---

## 8. UX and Accessibility

- Responsive mobile, tablet, and desktop layouts.
- Modern education-oriented branding.
- Expressive typography, controlled color accents, and subtle motion.
- Admin dashboard prioritizes tables, filters, forms, and calendar views.
- Teacher dashboard prioritizes today's lessons, assigned courses, and pending grading.
- Student dashboard prioritizes next lesson, progress, assignments, and course access.
- Light/dark theme support.
- Target WCAG 2.2 AA:
  - Keyboard navigation
  - Visible focus
  - Accessible form labels
  - Sufficient contrast
  - Semantic headings
  - Accessible dialogs
  - Reduced-motion support
- Test Arabic RTL in all critical workflows.

---

## 9. Testing and Acceptance Criteria

### Backend Tests

Test:

- Course validation
- Enrollment activation
- Lesson unlocking
- Grading
- Payment state transitions
- PostgreSQL repositories and migrations
- Timezone boundaries
- Cancelled and makeup lessons
- Notification deduplication

Security tests must prove:

- Student A cannot access Student B's records.
- Teachers cannot access unassigned courses.
- Anonymous users cannot access private APIs.
- Failed or unverified payment webhooks cannot activate enrollments.
- Duplicate webhooks do not duplicate activation.
- Locked lessons cannot be accessed through direct API calls.

### Frontend Tests

Test:

- Forms
- Course cards
- Progress displays
- Assignment question types
- Locale switcher
- Theme switcher

### End-to-End Tests

1. Visitor requests a trial lesson.
2. Admin creates a course, teacher, student, and enrollment.
3. Student pays and enrollment activates after verified webhook.
4. Teacher publishes a lesson and assignment.
5. Student completes the assignment and unlocks the next lesson.
6. Teacher grades a file/audio submission.

Verify RTL and light/dark themes at common viewport sizes.

### Definition of Done

Every feature must include:

- Database migration where needed.
- DTO validation.
- Consistent API errors.
- Authorization and ownership tests.
- UI loading, empty, success, and error states.
- Arabic, English, and German translations.
- Updated documentation.
- No committed secrets.
- Actual test/build results.

---

## 10. Implementation Phases

### Phase 0 — Repository Audit

- Inspect the starter repository.
- Report implemented and missing features.
- Identify security-sensitive and incomplete code.
- Confirm Java, Maven, and Node versions.
- Identify build and test commands.
- Preserve useful existing work.

### Phase 1 — Foundation

- Establish backend module conventions.
- Add API error handling and validation.
- Configure OpenAPI.
- Configure health endpoint.
- Configure PostgreSQL and Flyway validation.
- Add Docker Compose for local PostgreSQL.
- Document environment variables and local setup.
- Add CI build and test workflow.

### Phase 2 — Authentication and Authorization

- Secure login/logout.
- Account activation.
- Password reset.
- Current-user endpoint.
- Role-based access.
- Resource ownership checks.
- Replace permissive SecurityConfig.
- Add security tests.

### Phase 3 — Courses, Users, and Enrollment

- CRUD teacher and student profiles.
- CRUD courses.
- Assign teachers to courses.
- Enrollment lifecycle.
- Invitation and activation flow.
- Admin and teacher UI foundations.

### Phase 4 — Scheduling and Content

- Lesson CRUD.
- Calendar views.
- Cancellation and makeup workflows.
- Private media uploads.
- Availability policies.
- Zoom adapter.
- Scheduled reminder jobs.

### Phase 5 — Assignments and Progress

- Assignment authoring for all question types.
- Student attempts.
- File/audio submissions.
- Auto-grading.
- Teacher grading.
- Progress dashboards.
- Strict lesson unlocking.

### Phase 6 — Payments

- Payment provider adapter.
- Checkout sessions.
- Signed and idempotent webhooks.
- Enrollment activation.
- Payment failure and cancellation handling.
- Refund workflows.
- Payment history UI and tests.

### Phase 7 — Public Website and CMS

- Localized public pages.
- Course catalog.
- News, events, and gallery.
- Contact form.
- Trial booking.
- CMS administration.
- SEO metadata.
- Accessible responsive design.

### Phase 8 — Notifications and Production Readiness

- Localized email templates.
- Five-minute Zoom reminders.
- Retry and deduplication logic.
- Observability.
- Backups.
- Privacy workflows.
- Deployment documentation.
- Security review.

---

## 11. Claude Code Working Instructions

1. Treat this document as the product requirements specification.
2. First inspect the repository and summarize implemented versus missing functionality.
3. Propose a short checklist for the current phase.
4. Implement only the first logical slice.
5. Make small, reviewable changes.
6. Do not claim tests passed unless they were actually run.
7. Never use permissive security defaults in production code.
8. Do not invent payment, Zoom, SMTP credentials, or legal copy.
9. Mark external dependencies as TODO and explain required configuration.
10. Keep database migrations forward-only once applied.
11. At the end of each iteration, report:
    - Implemented functionality
    - Files changed
    - Tests/build results
    - Known limitations
    - Recommended next task

---

## 12. Initial Task

Begin with **Phase 0 and Phase 1**.

Audit the existing starter and make local development reproducible:

- PostgreSQL via Docker Compose.
- Flyway migration validation.
- Backend tests.
- Frontend build.
- Documented environment configuration.
- Clear local startup instructions.

Do not implement payments or Zoom integration until authentication and domain boundaries have been reviewed.


**Recommended next step:** Place this file in the project root, open the repository in Claude Code, and ask it to follow the `Initial Task` section.
