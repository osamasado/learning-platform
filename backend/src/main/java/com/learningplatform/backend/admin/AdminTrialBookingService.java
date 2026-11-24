package com.learningplatform.backend.admin;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.trial.TrialBooking;
import com.learningplatform.backend.trial.TrialBookingRepository;
import com.learningplatform.backend.trial.TrialBookingStatus;

import lombok.RequiredArgsConstructor;

/**
 * Lets admins see trial lesson requests submitted through the public form (#99) and record how
 * each one was followed up. Any status can be set from any other so a mistaken click can be
 * corrected; the value is limited to the four statuses the table's check constraint allows.
 */
@Service
@RequiredArgsConstructor
public class AdminTrialBookingService {

    private static final Set<String> STATUSES = Set.of(TrialBookingStatus.NEW, TrialBookingStatus.CONTACTED,
            TrialBookingStatus.CONVERTED, TrialBookingStatus.CANCELLED);

    private final TrialBookingRepository trialBookingRepository;

    @Transactional(readOnly = true)
    public List<AdminTrialBookingDto> listTrialBookings(String status) {
        List<TrialBooking> bookings;
        if (status == null || status.isBlank()) {
            bookings = trialBookingRepository.findAllWithCourse();
        } else if (STATUSES.contains(status)) {
            bookings = trialBookingRepository.findByStatusWithCourse(status);
        } else {
            throw new InvalidRequestException("Unknown status '" + status + "'.");
        }
        return bookings.stream().map(this::toDto).toList();
    }

    @Transactional
    public AdminTrialBookingDto updateStatus(UUID id, String status) {
        TrialBooking booking = trialBookingRepository.findByIdWithCourse(id)
                .orElseThrow(() -> new NoSuchElementException("No trial booking found with id '" + id + "'"));
        booking.setStatus(status);
        return toDto(trialBookingRepository.save(booking));
    }

    private AdminTrialBookingDto toDto(TrialBooking booking) {
        return new AdminTrialBookingDto(
                booking.getId(),
                booking.getCourse().getId(),
                booking.getCourse().getSlug(),
                booking.getFullName(),
                booking.getEmail(),
                booking.getMessage(),
                booking.getStatus(),
                booking.getCreatedAt());
    }
}
