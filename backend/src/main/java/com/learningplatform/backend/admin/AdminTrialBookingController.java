package com.learningplatform.backend.admin;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/trial-bookings")
@RequiredArgsConstructor
public class AdminTrialBookingController {

    private final AdminTrialBookingService adminTrialBookingService;

    @GetMapping
    public List<AdminTrialBookingDto> listTrialBookings(@RequestParam(required = false) String status) {
        return adminTrialBookingService.listTrialBookings(status);
    }

    @PatchMapping("/{id}")
    public AdminTrialBookingDto updateStatus(@PathVariable UUID id,
            @Valid @RequestBody UpdateTrialBookingStatusRequest request) {
        return adminTrialBookingService.updateStatus(id, request.status());
    }
}
