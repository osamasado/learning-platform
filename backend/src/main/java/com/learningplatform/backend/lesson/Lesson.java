package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.UUID;

import com.learningplatform.backend.course.Course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A scheduled session within a course; see the {@code lessons} table in CLAUDE.md's data model. */
@Entity
@Table(name = "lessons")
@Getter
@Setter
@NoArgsConstructor
public class Lesson {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false)
    private String title;

    private String description;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "meeting_url")
    private String meetingUrl;

    /** Id of the meeting a MeetingProvider created for this lesson; null for manual links. */
    @Column(name = "meeting_external_id")
    private String meetingExternalId;

    @Column(nullable = false)
    private String status;

    @Column(name = "availability_mode", nullable = false)
    private String availabilityMode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaces_lesson_id")
    private Lesson replacesLesson;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
