package com.learningplatform.backend.notification;

import java.util.List;
import java.util.Optional;

/**
 * The built-in email for one notification type: its default subject and body (English) and the
 * placeholders an admin may use in a custom version. Placeholders look like {@code {{name}}}.
 * TODO: the defaults are neutral operational wording, not reviewed legal or marketing copy.
 */
public record NotificationTemplateDefinition(
        String type,
        String label,
        String audience,
        String defaultSubject,
        String defaultBody,
        List<Placeholder> placeholders) {

    public record Placeholder(String name, String description, String sample) {
    }

    public static final List<NotificationTemplateDefinition> ALL = List.of(
            new NotificationTemplateDefinition(NotificationType.TRIAL_BOOKING, "Trial lesson request", "Staff",
                    "New trial lesson request: {{courseSlug}}",
                    "Full name: {{fullName}}\nEmail: {{email}}\nCourse: {{courseSlug}}\nMessage: {{message}}",
                    List.of(
                            new Placeholder("fullName", "Name of the visitor", "Tina Trial"),
                            new Placeholder("email", "Email of the visitor", "tina@example.com"),
                            new Placeholder("courseSlug", "Course the visitor is interested in", "german-a1"),
                            new Placeholder("message", "Message of the visitor, or (none)", "Evenings, please."))),
            new NotificationTemplateDefinition(NotificationType.CONTACT_MESSAGE, "Contact form message", "Staff",
                    "New contact message from {{fullName}}",
                    "Full name: {{fullName}}\nEmail: {{email}}\nMessage: {{message}}",
                    List.of(
                            new Placeholder("fullName", "Name of the sender", "Sam Sender"),
                            new Placeholder("email", "Email of the sender", "sam@example.com"),
                            new Placeholder("message", "The message", "Do you offer weekend classes?"))),
            new NotificationTemplateDefinition(NotificationType.LESSON_CANCELLED, "Lesson cancelled", "Students",
                    "Lesson cancelled: {{lessonTitle}}",
                    "Your lesson '{{lessonTitle}}' ({{courseSlug}}) has been cancelled. Reason: {{reason}}",
                    List.of(
                            new Placeholder("lessonTitle", "Title of the cancelled lesson", "Greetings"),
                            new Placeholder("courseSlug", "Course of the lesson", "german-a1"),
                            new Placeholder("reason", "Reason given by the admin", "Teacher is ill"))),
            new NotificationTemplateDefinition(NotificationType.LESSON_MAKEUP_SCHEDULED, "Makeup lesson scheduled",
                    "Students",
                    "Makeup lesson scheduled: {{lessonTitle}}",
                    "A makeup for the cancelled lesson '{{originalLessonTitle}}' ({{courseSlug}}) is scheduled for "
                            + "{{startsAt}}.",
                    List.of(
                            new Placeholder("lessonTitle", "Title of the makeup lesson", "Greetings (makeup)"),
                            new Placeholder("originalLessonTitle", "Title of the cancelled lesson", "Greetings"),
                            new Placeholder("courseSlug", "Course of the lesson", "german-a1"),
                            new Placeholder("startsAt", "Start of the makeup lesson", "2026-12-01T17:00:00Z"))),
            new NotificationTemplateDefinition(NotificationType.LESSON_REMINDER, "Lesson reminder",
                    "Students and teachers",
                    "Lesson reminder: {{lessonTitle}}",
                    "Your lesson '{{lessonTitle}}' ({{courseSlug}}) starts at {{startsAt}} (UTC).{{joinLine}}",
                    List.of(
                            new Placeholder("lessonTitle", "Title of the lesson", "Greetings"),
                            new Placeholder("courseSlug", "Course of the lesson", "german-a1"),
                            new Placeholder("startsAt", "Start of the lesson", "2026-12-01T17:00:00Z"),
                            new Placeholder("joinLine", "\" Join: <link>\" when the lesson has a meeting link, "
                                    + "otherwise empty", " Join: https://meet.example.com/abc"))));

    public static Optional<NotificationTemplateDefinition> find(String type) {
        return ALL.stream().filter(definition -> definition.type().equals(type)).findFirst();
    }
}
