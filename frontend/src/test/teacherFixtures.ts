import type {
  CalendarLesson,
  Submission,
  TeacherAssignment,
  TeacherAttempt,
  TeacherCourseProgress,
  TeacherDashboard,
  TeacherLesson,
  TeacherQuestionAnswer,
} from "../api/types";

export function calendarLesson(overrides: Partial<CalendarLesson> = {}): CalendarLesson {
  return {
    id: "l1",
    courseId: "c1",
    courseSlug: "german-a1",
    title: "Greetings",
    sequenceNumber: 1,
    startsAt: "2026-11-20T09:30:00",
    endsAt: null,
    status: "published",
    ...overrides,
  };
}

export function teacherDashboard(overrides: Partial<TeacherDashboard> = {}): TeacherDashboard {
  return {
    pendingGradingTotal: 1,
    courses: [
      {
        courseId: "c1",
        slug: "german-a1",
        title: "German A1",
        activeStudents: 2,
        lessons: 3,
        averageCompletionPercent: 40,
        pendingGrading: 1,
      },
    ],
    pendingSubmissions: [
      {
        attemptId: "t1",
        assignmentId: "a1",
        assignmentTitle: "Quiz 1",
        courseId: "c1",
        attemptNumber: 1,
        student: { id: "s1", fullName: "Sam Student", email: "sam@example.test" },
        submittedAt: "2026-11-19T12:00:00Z",
      },
    ],
    ...overrides,
  };
}

export function teacherCourseProgress(overrides: Partial<TeacherCourseProgress> = {}): TeacherCourseProgress {
  return {
    courseId: "c1",
    slug: "german-a1",
    title: "German A1",
    totalLessons: 3,
    requiredAssignments: 2,
    students: [
      {
        studentId: "s1",
        fullName: "Sam Student",
        email: "sam@example.test",
        completedLessons: 1,
        percentComplete: 33,
        requiredAssignmentsPassed: 1,
        lastActivityAt: "2026-11-19T12:00:00Z",
      },
      {
        studentId: "s2",
        fullName: "Kim Student",
        email: "kim@example.test",
        completedLessons: 0,
        percentComplete: 0,
        requiredAssignmentsPassed: 0,
        lastActivityAt: null,
      },
    ],
    ...overrides,
  };
}

export function teacherLesson(overrides: Partial<TeacherLesson> = {}): TeacherLesson {
  return { id: "l1", courseId: "c1", title: "Greetings", sequenceNumber: 1, status: "published", ...overrides };
}

export function teacherAssignment(overrides: Partial<TeacherAssignment> = {}): TeacherAssignment {
  return {
    id: "a1",
    lessonId: "l1",
    title: "Quiz 1",
    status: "published",
    dueAt: null,
    maxScore: 10,
    passPercentage: 60,
    ...overrides,
  };
}

export function submission(overrides: Partial<Submission> = {}): Submission {
  return {
    attemptId: "t1",
    attemptNumber: 1,
    status: "submitted",
    student: { id: "s1", fullName: "Sam Student", email: "sam@example.test" },
    submittedAt: "2026-11-19T12:00:00Z",
    score: null,
    maxScore: 10,
    gradedAt: null,
    pendingAnswers: 2,
    ...overrides,
  };
}

export function questionAnswer(overrides: Partial<TeacherQuestionAnswer> = {}): TeacherQuestionAnswer {
  return {
    questionId: "q1",
    questionType: "short_text",
    prompt: "Say hello",
    points: 2,
    autoGraded: false,
    answered: true,
    selectedOptions: [],
    textResponse: "Guten Tag",
    mediaAssetId: null,
    fileName: null,
    correct: null,
    score: null,
    feedback: null,
    ...overrides,
  };
}

export function teacherAttempt(overrides: Partial<TeacherAttempt> = {}): TeacherAttempt {
  return {
    id: "t1",
    assignmentId: "a1",
    attemptNumber: 1,
    status: "submitted",
    student: { id: "s1", fullName: "Sam Student", email: "sam@example.test" },
    startedAt: "2026-11-19T11:00:00Z",
    submittedAt: "2026-11-19T12:00:00Z",
    score: null,
    maxScore: 10,
    gradedAt: null,
    graderId: null,
    feedback: null,
    questions: [questionAnswer()],
    ...overrides,
  };
}
