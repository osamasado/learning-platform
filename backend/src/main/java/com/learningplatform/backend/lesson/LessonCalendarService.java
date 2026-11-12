package com.learningplatform.backend.lesson;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;

import lombok.RequiredArgsConstructor;

/**
 * Date-range lesson queries for the admin (all courses) and teacher (assigned courses only)
 * calendar views.
 *
 * <p>Timezone handling: the range is an absolute half-open interval {@code [from, to)} of UTC
 * instants. The client turns the user's local day/week/month boundaries into instants, so a lesson
 * that starts exactly at {@code from} is included and one that starts exactly at {@code to} belongs
 * to the next range. The server never guesses a timezone. Lessons without a start time are not
 * scheduled yet and never appear in a calendar.
 */
@Service
@RequiredArgsConstructor
public class LessonCalendarService {

    /** Enough for a six-week month grid, small enough to keep the response bounded. */
    static final Duration MAX_RANGE = Duration.ofDays(62);

    private final LessonRepository lessonRepository;

    @Transactional(readOnly = true)
    public List<CalendarLessonDto> adminCalendar(Instant from, Instant to, UUID courseId) {
        requireValidRange(from, to);
        List<Lesson> lessons = courseId == null
                ? lessonRepository.findScheduledBetween(from, to)
                : lessonRepository.findScheduledBetweenForCourse(from, to, courseId);
        return lessons.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<CalendarLessonDto> teacherCalendar(UUID teacherId, Instant from, Instant to) {
        requireValidRange(from, to);
        return lessonRepository.findScheduledBetweenForTeacher(from, to, teacherId).stream()
                .map(this::toDto)
                .toList();
    }

    private void requireValidRange(Instant from, Instant to) {
        if (!to.isAfter(from)) {
            throw new InvalidRequestException("'to' must be after 'from'.");
        }
        if (Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new InvalidRequestException(
                    "The requested range is too long; at most " + MAX_RANGE.toDays() + " days are allowed.");
        }
    }

    private CalendarLessonDto toDto(Lesson lesson) {
        return new CalendarLessonDto(lesson.getId(), lesson.getCourse().getId(), lesson.getCourse().getSlug(),
                lesson.getTitle(), lesson.getSequenceNumber(), lesson.getStartsAt(), lesson.getEndsAt(),
                lesson.getStatus());
    }
}
