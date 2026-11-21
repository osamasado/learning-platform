import type { ArticleDetail, ArticleSummary, CourseDetail, CourseSummary } from "../api/types";

export function course(overrides: Partial<CourseSummary> = {}): CourseSummary {
  return {
    slug: "german-a1",
    title: "German A1",
    description: "Start speaking German from day one.",
    level: "beginner",
    language: "de",
    durationWeeks: 12,
    ...overrides,
  };
}

export function courseDetail(overrides: Partial<CourseDetail> = {}): CourseDetail {
  return { ...course(), syllabusHighlights: ["Greetings", "Numbers"], ...overrides };
}

export function article(overrides: Partial<ArticleSummary> = {}): ArticleSummary {
  return {
    slug: "new-term",
    title: "New term starts in January",
    excerpt: "Enrolment is open.",
    publishedOn: "2026-11-12",
    ...overrides,
  };
}

export function articleDetail(overrides: Partial<ArticleDetail> = {}): ArticleDetail {
  return { ...article(), body: "Full article text.", ...overrides };
}
