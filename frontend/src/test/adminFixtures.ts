import type {
  AdminArticle,
  AdminCourse,
  AdminEnrollment,
  AdminTrialBooking,
  AdminUser,
  NotificationSettings,
  NotificationTemplate,
} from "../api/types";

const timestamps = { createdAt: "2026-11-01T10:00:00Z", updatedAt: "2026-11-02T10:00:00Z" };

export function adminUser(overrides: Partial<AdminUser> = {}): AdminUser {
  return {
    id: "u1",
    email: "teacher@example.test",
    fullName: "Dev Teacher",
    role: "teacher",
    status: "active",
    locale: "en",
    ...timestamps,
    ...overrides,
  };
}

export function adminCourse(overrides: Partial<AdminCourse> = {}): AdminCourse {
  return {
    id: "c1",
    slug: "german-a1",
    status: "published",
    level: "Beginner",
    language: "de",
    durationWeeks: 12,
    syllabusHighlights: ["Greetings"],
    translations: [{ locale: "en", title: "German A1", description: "Start German." }],
    ...timestamps,
    ...overrides,
  };
}

export function adminArticle(overrides: Partial<AdminArticle> = {}): AdminArticle {
  return {
    id: "ar1",
    slug: "new-term",
    status: "published",
    publishedOn: "2026-11-12",
    translations: [{ locale: "en", title: "New term", excerpt: "Enrolment open.", body: "Details." }],
    ...timestamps,
    ...overrides,
  };
}

export function adminTrialBooking(overrides: Partial<AdminTrialBooking> = {}): AdminTrialBooking {
  return {
    id: "t1",
    courseId: "c1",
    courseSlug: "german-a1",
    fullName: "Tina Trial",
    email: "tina@example.test",
    message: "Weekday evenings, please.",
    status: "new",
    createdAt: "2026-11-20T09:30:00Z",
    ...overrides,
  };
}

export function notificationSettings(overrides: Partial<NotificationSettings> = {}): NotificationSettings {
  return {
    sender: "log",
    workerEnabled: true,
    maxAttempts: 5,
    staffAddress: "staff@school.test",
    fromAddress: "noreply@school.test",
    fromName: "Language School",
    smtp: { host: "smtp.school.test", port: 587, username: "mailer", passwordSet: false, auth: true, startTls: true },
    types: [
      { type: "trial_booking", label: "Trial lesson request", audience: "Staff", enabled: true },
      { type: "lesson_reminder", label: "Lesson reminder", audience: "Students and teachers", enabled: true },
    ],
    encryptionConfigured: true,
    deliveryBlockedReason: null,
    ...overrides,
  };
}

export function notificationTemplate(overrides: Partial<NotificationTemplate> = {}): NotificationTemplate {
  return {
    type: "trial_booking",
    label: "Trial lesson request",
    audience: "Staff",
    locale: "en",
    subject: "New trial lesson request: {{courseSlug}}",
    body: "Name: {{fullName}}\nCourse: {{courseSlug}}",
    custom: false,
    defaultSubject: "New trial lesson request: {{courseSlug}}",
    defaultBody: "Name: {{fullName}}\nCourse: {{courseSlug}}",
    placeholders: [
      { name: "fullName", description: "Name of the visitor", sample: "Tina Trial" },
      { name: "courseSlug", description: "Course the visitor is interested in", sample: "german-a1" },
    ],
    ...overrides,
  };
}

export function adminEnrollment(overrides: Partial<AdminEnrollment> = {}): AdminEnrollment {
  return {
    id: "e1",
    courseId: "c1",
    courseSlug: "german-a1",
    studentId: "s1",
    studentEmail: "sam@example.test",
    studentFullName: "Sam Student",
    status: "active",
    enrolledAt: "2026-11-01T10:00:00Z",
    activatedAt: "2026-11-02T10:00:00Z",
    ...timestamps,
    ...overrides,
  };
}
