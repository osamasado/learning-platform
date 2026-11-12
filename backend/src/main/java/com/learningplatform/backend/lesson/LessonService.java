package com.learningplatform.backend.lesson;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.media.MediaAsset;
import com.learningplatform.backend.media.MediaAssetRepository;
import com.learningplatform.backend.meeting.LessonMeetingEvent;

import lombok.RequiredArgsConstructor;

/**
 * Lesson and lesson-content CRUD shared by the admin and teacher APIs. Authorization (role and
 * teacher-course assignment) is enforced by the callers; this service only enforces data rules.
 * Cancellation, makeups, student availability enforcement, and media uploads are later Phase 4
 * slices.
 */
@Service
@RequiredArgsConstructor
public class LessonService {

    private static final String DEFAULT_AVAILABILITY_MODE = "sequential";
    private static final String TEXT = "text";
    private static final String LINK = "link";

    private final LessonRepository lessonRepository;
    private final LessonContentRepository lessonContentRepository;
    private final CourseRepository courseRepository;
    private final MediaAssetRepository mediaAssetRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<LessonDto> listLessons(UUID courseId) {
        requireCourse(courseId);
        return lessonRepository.findByCourseId(courseId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public LessonDto getLesson(UUID lessonId) {
        return toDto(requireLesson(lessonId));
    }

    @Transactional
    public LessonDto createLesson(UUID courseId, CreateLessonRequest request) {
        Course course = requireCourse(courseId);
        requireValidSchedule(request.startsAt(), request.endsAt());
        requireSequenceFree(courseId, request.sequenceNumber());

        Instant now = Instant.now();
        Lesson lesson = new Lesson();
        lesson.setCourse(course);
        lesson.setTitle(request.title().strip());
        lesson.setDescription(request.description());
        lesson.setSequenceNumber(request.sequenceNumber());
        lesson.setStartsAt(request.startsAt());
        lesson.setEndsAt(request.endsAt());
        lesson.setMeetingUrl(request.meetingUrl());
        lesson.setStatus(request.status() == null ? LessonStatus.DRAFT : request.status());
        lesson.setAvailabilityMode(
                request.availabilityMode() == null ? DEFAULT_AVAILABILITY_MODE : request.availabilityMode());
        lesson.setCreatedAt(now);
        lesson.setUpdatedAt(now);
        Lesson saved = lessonRepository.save(lesson);
        eventPublisher.publishEvent(new LessonMeetingEvent(saved.getId(), LessonMeetingEvent.Action.SYNC));
        return toDto(saved);
    }

    @Transactional
    public LessonDto updateLesson(UUID lessonId, UpdateLessonRequest request) {
        Lesson lesson = requireEditableLesson(lessonId);

        if (request.title() != null) {
            lesson.setTitle(request.title().strip());
        }
        if (request.description() != null) {
            lesson.setDescription(request.description());
        }
        if (request.sequenceNumber() != null && request.sequenceNumber() != lesson.getSequenceNumber()) {
            requireSequenceFree(lesson.getCourse().getId(), request.sequenceNumber());
            lesson.setSequenceNumber(request.sequenceNumber());
        }
        if (request.startsAt() != null) {
            lesson.setStartsAt(request.startsAt());
        }
        if (request.endsAt() != null) {
            lesson.setEndsAt(request.endsAt());
        }
        requireValidSchedule(lesson.getStartsAt(), lesson.getEndsAt());
        if (request.meetingUrl() != null) {
            lesson.setMeetingUrl(request.meetingUrl());
        }
        if (request.status() != null) {
            lesson.setStatus(request.status());
        }
        if (request.availabilityMode() != null) {
            lesson.setAvailabilityMode(request.availabilityMode());
        }
        lesson.setUpdatedAt(Instant.now());
        Lesson saved = lessonRepository.saveAndFlush(lesson);
        eventPublisher.publishEvent(new LessonMeetingEvent(saved.getId(), LessonMeetingEvent.Action.SYNC));
        return toDto(saved);
    }

    /** Only drafts can be deleted; anything students may have seen must be cancelled instead (later slice). */
    @Transactional
    public void deleteLesson(UUID lessonId) {
        Lesson lesson = requireLesson(lessonId);
        if (!LessonStatus.DRAFT.equals(lesson.getStatus())) {
            throw new InvalidRequestException("Only draft lessons can be deleted; cancel the lesson instead.");
        }
        lessonRepository.delete(lesson);
    }

    @Transactional(readOnly = true)
    public List<LessonContentDto> listContents(UUID lessonId) {
        requireLesson(lessonId);
        return lessonContentRepository.findByLessonId(lessonId).stream().map(this::toDto).toList();
    }

    @Transactional
    public LessonContentDto addContent(UUID lessonId, CreateLessonContentRequest request) {
        Lesson lesson = requireEditableLesson(lessonId);
        MediaAsset mediaAsset = resolveMedia(request.contentType(), request.resourceUrl(), request.mediaAssetId());
        requirePayload(request.contentType(), request.bodyText(), request.resourceUrl(), mediaAsset != null);

        Instant now = Instant.now();
        LessonContent content = new LessonContent();
        content.setLesson(lesson);
        content.setContentType(request.contentType());
        content.setTitle(request.title().strip());
        content.setBodyText(request.bodyText());
        content.setResourceUrl(request.resourceUrl());
        content.setMediaAsset(mediaAsset);
        content.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        content.setCreatedAt(now);
        content.setUpdatedAt(now);
        return toDto(lessonContentRepository.save(content));
    }

    @Transactional
    public LessonContentDto updateContent(UUID lessonId, UUID contentId, UpdateLessonContentRequest request) {
        requireEditableLesson(lessonId);
        LessonContent content = requireContent(lessonId, contentId);

        if (request.title() != null) {
            content.setTitle(request.title().strip());
        }
        if (request.bodyText() != null) {
            content.setBodyText(request.bodyText());
        }
        if (request.resourceUrl() != null) {
            if (content.getMediaAsset() != null) {
                throw new InvalidRequestException(
                        "This content uses an uploaded file; delete it and add new content to use a URL instead.");
            }
            content.setResourceUrl(request.resourceUrl());
        }
        if (request.sortOrder() != null) {
            content.setSortOrder(request.sortOrder());
        }
        requirePayload(content.getContentType(), content.getBodyText(), content.getResourceUrl(),
                content.getMediaAsset() != null);
        content.setUpdatedAt(Instant.now());
        return toDto(lessonContentRepository.save(content));
    }

    @Transactional
    public void deleteContent(UUID lessonId, UUID contentId) {
        requireEditableLesson(lessonId);
        lessonContentRepository.delete(requireContent(lessonId, contentId));
    }

    private void requirePayload(String contentType, String bodyText, String resourceUrl, boolean hasMedia) {
        boolean hasUrl = resourceUrl != null && !resourceUrl.isBlank();
        if (TEXT.equals(contentType)) {
            if (bodyText == null || bodyText.isBlank()) {
                throw new InvalidRequestException("Text content requires bodyText.");
            }
        } else if (LINK.equals(contentType)) {
            if (!hasUrl) {
                throw new InvalidRequestException("Link content requires resourceUrl.");
            }
        } else if (!hasUrl && !hasMedia) {
            throw new InvalidRequestException(
                    "Content of type '" + contentType + "' requires resourceUrl or an uploaded file.");
        }
    }

    /** Resolves and validates an uploaded asset for a new content item; null when none was given. */
    private MediaAsset resolveMedia(String contentType, String resourceUrl, UUID mediaAssetId) {
        if (mediaAssetId == null) {
            return null;
        }
        if (TEXT.equals(contentType) || LINK.equals(contentType)) {
            throw new InvalidRequestException("Only video, audio, and document content can use an uploaded file.");
        }
        if (resourceUrl != null && !resourceUrl.isBlank()) {
            throw new InvalidRequestException("Provide either resourceUrl or mediaAssetId, not both.");
        }
        MediaAsset asset = mediaAssetRepository.findById(mediaAssetId)
                .orElseThrow(() -> new InvalidRequestException("Unknown media asset '" + mediaAssetId + "'."));
        String mime = asset.getContentType();
        boolean compatible = switch (contentType) {
            case "video" -> mime.startsWith("video/");
            case "audio" -> mime.startsWith("audio/");
            default -> mime.equals("application/pdf") || mime.startsWith("image/");
        };
        if (!compatible) {
            throw new InvalidRequestException(
                    "The uploaded file (" + mime + ") does not fit content of type '" + contentType + "'.");
        }
        return asset;
    }

    private void requireValidSchedule(Instant startsAt, Instant endsAt) {
        if (startsAt != null && endsAt != null && !endsAt.isAfter(startsAt)) {
            throw new InvalidRequestException("endsAt must be after startsAt.");
        }
    }

    private void requireSequenceFree(UUID courseId, int sequenceNumber) {
        if (lessonRepository.existsByCourseIdAndSequenceNumberAndStatusNot(courseId, sequenceNumber,
                LessonStatus.CANCELLED)) {
            throw new InvalidRequestException(
                    "Another lesson in this course already uses sequence number " + sequenceNumber + ".");
        }
    }

    private Course requireCourse(UUID courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new NoSuchElementException("No course found with id '" + courseId + "'"));
    }

    private Lesson requireLesson(UUID lessonId) {
        return lessonRepository.findById(lessonId)
                .orElseThrow(() -> new NoSuchElementException("No lesson found with id '" + lessonId + "'"));
    }

    private Lesson requireEditableLesson(UUID lessonId) {
        Lesson lesson = requireLesson(lessonId);
        if (LessonStatus.CANCELLED.equals(lesson.getStatus()) || LessonStatus.COMPLETED.equals(lesson.getStatus())) {
            throw new InvalidRequestException("A " + lesson.getStatus() + " lesson can no longer be edited.");
        }
        return lesson;
    }

    private LessonContent requireContent(UUID lessonId, UUID contentId) {
        return lessonContentRepository.findByIdAndLessonId(contentId, lessonId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No content found with id '" + contentId + "' in lesson '" + lessonId + "'"));
    }

    private LessonDto toDto(Lesson lesson) {
        return new LessonDto(lesson.getId(), lesson.getCourse().getId(), lesson.getTitle(),
                lesson.getDescription(), lesson.getSequenceNumber(), lesson.getStartsAt(), lesson.getEndsAt(),
                lesson.getMeetingUrl(), lesson.getStatus(), lesson.getAvailabilityMode(),
                lesson.getReplacesLesson() == null ? null : lesson.getReplacesLesson().getId(),
                lesson.getCancelledAt(), lesson.getCancellationReason(), lesson.getVersion(),
                lesson.getCreatedAt(), lesson.getUpdatedAt());
    }

    private LessonContentDto toDto(LessonContent content) {
        return new LessonContentDto(content.getId(), content.getLesson().getId(), content.getContentType(),
                content.getTitle(), content.getBodyText(), content.getResourceUrl(),
                content.getMediaAsset() == null ? null : content.getMediaAsset().getId(), content.getSortOrder());
    }
}
