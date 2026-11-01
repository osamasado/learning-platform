package com.learningplatform.backend.trial;

import java.time.Instant;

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

        String subject = "New trial lesson request: " + course.getSlug();
        String body = "Full name: " + request.fullName() + "\n"
                + "Email: " + request.email() + "\n"
                + "Course: " + course.getSlug() + "\n"
                + "Message: " + (request.message() == null || request.message().isBlank()
                        ? "(none)" : request.message());
        notificationService.enqueue(NotificationType.TRIAL_BOOKING, request.email(), subject, body);
    }
}
