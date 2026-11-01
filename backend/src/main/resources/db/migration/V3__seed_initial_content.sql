-- Seeds the same demo content that previously lived in-memory in
-- CourseService/ArticleService, so switching to Postgres doesn't change
-- what the public-site demo shows.

INSERT INTO courses (id, slug, status, level, language, duration_weeks, syllabus_highlights) VALUES
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0001', 'arabic-for-beginners', 'published', 'Beginner', 'ar', 8,
     ARRAY['Arabic alphabet and pronunciation', 'Everyday conversation', 'Basic grammar patterns']),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0002', 'business-english', 'published', 'Intermediate', 'en', 10,
     ARRAY['Professional email writing', 'Meeting and negotiation language', 'Presentation skills']),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0003', 'german-a1', 'published', 'Beginner', 'de', 12,
     ARRAY['Core A1 vocabulary', 'Sentence structure basics', 'Exam-style practice']);

INSERT INTO course_translations (course_id, locale, title, description) VALUES
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0001', 'en', 'Arabic for Beginners',
     'Start speaking Modern Standard Arabic from day one with a focus on real conversation.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0002', 'en', 'Business English',
     'Sharpen the English you need for meetings, emails, and presentations at work.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0003', 'en', 'German A1 Foundations',
     'A structured path to the A1 level, aligned with the Goethe-Institut exam.');

INSERT INTO articles (id, slug, status, published_on) VALUES
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0001', 'new-term-starts-january', 'published', '2026-11-01'),
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0002', 'free-trial-lesson-offer', 'published', '2026-10-15');

INSERT INTO article_translations (article_id, locale, title, excerpt, body) VALUES
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0001', 'en', 'New Term Starts in January',
     'Enrollment is now open for our January term across all languages.',
     'We''re excited to open enrollment for the January term. Classes are available in Arabic, '
     || 'English, and German, across beginner through advanced levels. Spots are limited '
     || 'in each cohort to keep class sizes small and conversation-focused.'),
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0002', 'en', 'Book a Free Trial Lesson',
     'Not sure which course fits you best? Book a free trial lesson with one of our teachers.',
     'Choosing the right course can be hard. That''s why every prospective student can book a '
     || 'free, no-obligation trial lesson with one of our teachers before enrolling.');
