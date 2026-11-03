package com.learningplatform.backend.course;

import java.time.Instant;
import java.util.UUID;

import com.learningplatform.backend.security.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A teacher assigned to a course; see the {@code course_teachers} table in CLAUDE.md's data model. */
@Entity
@Table(name = "course_teachers")
@Getter
@Setter
@NoArgsConstructor
public class CourseTeacher {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", nullable = false)
    private User teacher;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
