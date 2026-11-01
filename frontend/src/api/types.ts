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
