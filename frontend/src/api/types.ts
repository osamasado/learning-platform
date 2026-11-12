export interface CourseSummary {
  slug: string;
  title: string;
  description: string;
  level: string;
  language: string;
  durationWeeks: number;
}

export interface CourseDetail extends CourseSummary {
  syllabusHighlights: string[];
}

export interface ArticleSummary {
  slug: string;
  title: string;
  excerpt: string;
  publishedOn: string;
}

export interface ArticleDetail extends ArticleSummary {
  body: string;
}

export interface TrialBookingRequest {
  fullName: string;
  email: string;
  interestedCourseSlug: string;
  message?: string;
}

export interface ContactRequest {
  fullName: string;
  email: string;
  message: string;
}

export interface CurrentUser {
  id: string;
  email: string;
  fullName: string;
  role: string;
  locale: string;
}

export interface AdminUser {
  id: string;
  email: string;
  fullName: string;
  role: string;
  status: string;
  locale: string;
  createdAt: string;
  updatedAt: string;
}

export interface AdminCourseTranslation {
  locale: string;
  title: string;
  description: string;
}

export interface AdminCourse {
  id: string;
  slug: string;
  status: string;
  level: string;
  language: string;
  durationWeeks: number;
  syllabusHighlights: string[];
  translations: AdminCourseTranslation[];
  createdAt: string;
  updatedAt: string;
}

export interface CalendarLesson {
  id: string;
  courseId: string;
  courseSlug: string;
  title: string;
  sequenceNumber: number;
  startsAt: string;
  endsAt: string | null;
  status: string;
}

export interface TeacherCourse {
  id: string;
  slug: string;
  title: string;
  status: string;
  level: string;
  language: string;
  durationWeeks: number;
}

export interface AdminEnrollment {
  id: string;
  courseId: string;
  courseSlug: string;
  studentId: string;
  studentEmail: string;
  studentFullName: string;
  status: string;
  enrolledAt: string;
  activatedAt: string | null;
  createdAt: string;
  updatedAt: string;
}
