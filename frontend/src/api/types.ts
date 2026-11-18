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

export interface StudentLesson {
  id: string;
  courseId: string;
  title: string;
  description: string | null;
  sequenceNumber: number;
  startsAt: string | null;
  endsAt: string | null;
  status: string;
  availabilityMode: string;
  locked: boolean;
  lockReason: string | null;
  progressStatus: string;
}

export interface StudentCourseSummary {
  courseId: string;
  slug: string;
  title: string;
  totalLessons: number;
  completedLessons: number;
  percentComplete: number;
  nextLesson: StudentLesson | null;
}

export interface StudentAssignmentProgress {
  assignmentId: string;
  lessonId: string;
  title: string;
  dueAt: string | null;
  requiredToUnlock: boolean;
  maxAttempts: number;
  attemptsUsed: number;
  status: "not_started" | "in_progress" | "submitted" | "graded";
  score: number | null;
  maxScore: number;
  passPercentage: number;
  passed: boolean;
}

export interface StudentCourseProgress {
  courseId: string;
  slug: string;
  title: string;
  totalLessons: number;
  completedLessons: number;
  percentComplete: number;
  nextLesson: StudentLesson | null;
  lessons: StudentLesson[];
  assignments: StudentAssignmentProgress[];
}

export interface LessonContent {
  id: string;
  lessonId: string;
  contentType: "text" | "video" | "audio" | "document" | "link";
  title: string;
  bodyText: string | null;
  resourceUrl: string | null;
  mediaAssetId: string | null;
  sortOrder: number;
}

export interface StudentLessonDetail {
  lesson: StudentLesson;
  meetingUrl: string | null;
  contents: LessonContent[];
}

export interface LessonProgress {
  lessonId: string;
  status: string;
  openedAt: string | null;
  completedAt: string | null;
}

export interface StudentAssignmentSummary {
  id: string;
  lessonId: string;
  title: string;
  instructions: string | null;
  dueAt: string | null;
  maxAttempts: number;
  attemptsUsed: number;
  requiredToUnlock: boolean;
  maxScore: number;
  passPercentage: number;
  score: number | null;
  passed: boolean;
}

export type QuestionType =
  | "single_choice"
  | "multiple_choice"
  | "true_false"
  | "short_text"
  | "file_upload"
  | "audio_upload";

export interface AssignmentQuestion {
  id: string;
  questionType: QuestionType;
  prompt: string;
  points: number;
  sortOrder: number;
  options: { id: string; text: string; sortOrder: number }[];
}

export interface StudentAssignment extends StudentAssignmentSummary {
  questions: AssignmentQuestion[];
}

export interface AttemptAnswer {
  questionId: string;
  selectedOptionIds: string[];
  textResponse: string | null;
  mediaAssetId: string | null;
  fileName: string | null;
  /** Result fields are only set once the attempt is graded. */
  correct: boolean | null;
  score: number | null;
  feedback: string | null;
}

export interface Attempt {
  id: string;
  assignmentId: string;
  attemptNumber: number;
  status: "in_progress" | "submitted" | "graded";
  startedAt: string;
  submittedAt: string | null;
  durationSeconds: number | null;
  score: number | null;
  maxScore: number | null;
  feedback: string | null;
  answers: AttemptAnswer[];
}

export interface AnswerInput {
  questionId: string;
  selectedOptionIds?: string[];
  textResponse?: string;
}

export interface SignedUrl {
  url: string;
  expiresAt: string;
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
