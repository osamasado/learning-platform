package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.UUID;

import com.learningplatform.backend.media.MediaAsset;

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

/** One piece of material attached to a lesson; see the {@code lesson_contents} table. */
@Entity
@Table(name = "lesson_contents")
@Getter
@Setter
@NoArgsConstructor
public class LessonContent {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(nullable = false)
    private String title;

    @Column(name = "body_text")
    private String bodyText;

    @Column(name = "resource_url")
    private String resourceUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "media_asset_id")
    private MediaAsset mediaAsset;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
