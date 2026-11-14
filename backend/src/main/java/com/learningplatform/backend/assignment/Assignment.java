package com.learningplatform.backend.assignment;

import java.time.Instant;
import java.util.UUID;

import com.learningplatform.backend.lesson.Lesson;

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

/** An assignment attached to a lesson; see the {@code assignments} table. */
@Entity
@Table(name = "assignments")
@Getter
@Setter
@NoArgsConstructor
public class Assignment {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Column(nullable = false)
    private String title;

    private String instructions;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "attempt_scoring", nullable = false)
    private String attemptScoring;

    @Column(name = "required_to_unlock", nullable = false)
    private boolean requiredToUnlock;

    /** Share of the maximum score (0-100) a student's result must reach to count as passed. */
    @Column(name = "pass_percentage", nullable = false)
    private int passPercentage = 50;

    @Column(nullable = false)
    private String status;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
