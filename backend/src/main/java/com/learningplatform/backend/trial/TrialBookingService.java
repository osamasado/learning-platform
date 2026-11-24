package com.learningplatform.backend.trial;

import java.time.Instant;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.course.Course;
import com.learningplatform.backend.course.CourseRepository;
import com.learningplatform.backend.course.CourseStatus;
import com.learningplatform.backend.notification.NotificationService;
import com.learningplatform.backend.notification.NotificationType;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TrialBookingService {

    private final CourseRepository courseRepository;
    private final TrialBookingRepository trialBookingRepository;
    private final NotificationService notificationService;

    @Transactional
    public void bookTrial(TrialBookingRequest request) {
        Course course = courseRepository.findBySlugAndStatus(request.interestedCourseSlug(), CourseStatus.PUBLISHED)
                .orElseThrow(() -> new InvalidRequestException(
                        "No published course found with slug '" + request.interestedCourseSlug() + "'"));

        TrialBooking booking = new TrialBooking();
        booking.setCourse(course);
        booking.setFullName(request.fullName());
        booking.setEmail(request.email());
        booking.setMessage(request.message());
        booking.setStatus(TrialBookingStatus.NEW);
        booking.setCreatedAt(Instant.now());
        trialBookingRepository.save(booking);

        notificationService.enqueueStaff(NotificationType.TRIAL_BOOKING, request.email(), Map.of(
                "fullName", request.fullName(),
                "email", request.email(),
                "courseSlug", course.getSlug(),
                "message", request.message() == null || request.message().isBlank() ? "(none)" : request.message()));
    }
}
