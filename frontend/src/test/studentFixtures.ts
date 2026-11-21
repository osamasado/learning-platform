import type {
  AssignmentQuestion,
  Attempt,
  AttemptAnswer,
  CurrentUser,
  LessonContent,
  StudentAssignment,
  StudentAssignmentProgress,
  StudentCourseProgress,
  StudentCourseSummary,
  StudentLesson,
} from "../api/types";

export function currentUser(overrides: Partial<CurrentUser> = {}): CurrentUser {
  return { id: "u1", email: "dev@example.test", fullName: "Dev Student", role: "student", locale: "en", ...overrides };
}

export function lesson(overrides: Partial<StudentLesson> = {}): StudentLesson {
  return {
    id: "l1",
    courseId: "c1",
    title: "Greetings",
    description: null,
    sequenceNumber: 1,
    startsAt: null,
    endsAt: null,
    status: "published",
    availabilityMode: "sequential",
    locked: false,
    lockReason: null,
    progressStatus: "not_started",
    ...overrides,
  };
}

export function courseSummary(overrides: Partial<StudentCourseSummary> = {}): StudentCourseSummary {
  return {
    courseId: "c1",
    slug: "german-a1",
    title: "German A1",
    totalLessons: 3,
    completedLessons: 1,
    percentComplete: 33,
    nextLesson: lesson(),
    ...overrides,
  };
}

export function assignmentProgress(overrides: Partial<StudentAssignmentProgress> = {}): StudentAssignmentProgress {
  return {
    assignmentId: "a1",
    lessonId: "l1",
    title: "Quiz 1",
    dueAt: null,
    requiredToUnlock: false,
    maxAttempts: 3,
    attemptsUsed: 1,
    status: "graded",
    score: 8,
    maxScore: 10,
    passPercentage: 60,
    passed: true,
    ...overrides,
  };
}

export function courseProgress(overrides: Partial<StudentCourseProgress> = {}): StudentCourseProgress {
  return {
    ...courseSummary(),
    lessons: [lesson(), lesson({ id: "l2", title: "Numbers", locked: true, lockReason: "previous_lesson_incomplete" })],
    assignments: [assignmentProgress()],
    ...overrides,
  };
}

export function lessonContent(overrides: Partial<LessonContent> = {}): LessonContent {
  return {
    id: "k1",
    lessonId: "l1",
    contentType: "text",
    title: "Intro",
    bodyText: "Hallo!",
    resourceUrl: null,
    mediaAssetId: null,
    sortOrder: 1,
    ...overrides,
  };
}

export function question(overrides: Partial<AssignmentQuestion> = {}): AssignmentQuestion {
  return {
    id: "q1",
    questionType: "single_choice",
    prompt: "How do you say hello?",
    points: 2,
    sortOrder: 1,
    options: [
      { id: "o1", text: "Hallo", sortOrder: 1 },
      { id: "o2", text: "Tschüss", sortOrder: 2 },
    ],
    ...overrides,
  };
}

export function answer(overrides: Partial<AttemptAnswer> = {}): AttemptAnswer {
  return {
    questionId: "q1",
    selectedOptionIds: [],
    textResponse: null,
    mediaAssetId: null,
    fileName: null,
    correct: null,
    score: null,
    feedback: null,
    ...overrides,
  };
}

export function attempt(overrides: Partial<Attempt> = {}): Attempt {
  return {
    id: "t1",
    assignmentId: "a1",
    attemptNumber: 1,
    status: "in_progress",
    startedAt: "2026-11-20T10:00:00Z",
    submittedAt: null,
    durationSeconds: null,
    score: null,
    maxScore: null,
    feedback: null,
    answers: [],
    ...overrides,
  };
}

export function studentAssignment(overrides: Partial<StudentAssignment> = {}): StudentAssignment {
  return {
    id: "a1",
    lessonId: "l1",
    title: "Quiz 1",
    instructions: "Answer all questions.",
    dueAt: null,
    maxAttempts: 3,
    attemptsUsed: 0,
    requiredToUnlock: false,
    maxScore: 10,
    passPercentage: 60,
    score: null,
    passed: false,
    questions: [question()],
    ...overrides,
  };
}
