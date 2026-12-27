package com.slotsync.controller;

import com.slotsync.dto.AppointmentDtos.AppointmentResponse;
import com.slotsync.dto.AppointmentDtos.BookAppointmentRequest;
import com.slotsync.dto.AppointmentDtos.CancelAppointmentRequest;
import com.slotsync.dto.AppointmentDtos.RescheduleAppointmentRequest;
import com.slotsync.dto.PageResponse;
import com.slotsync.entity.AppointmentStatus;
import com.slotsync.security.CustomUserDetails;
import com.slotsync.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Synchronous concurrency-safe appointment booking and lifecycle")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @PostMapping("/api/appointments")
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Book an available slot synchronously with pessimistic locking")
    public ResponseEntity<AppointmentResponse> book(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody BookAppointmentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(appointmentService.bookAppointment(
                        principal.getId(),
                        request.getSlotId(),
                        request.getReasonForVisit(),
                        request.getNotes()
                ));
    }

    @GetMapping("/api/appointments/my")
    @Operation(summary = "Get logged-in patient's appointment history (paginated)")
    public ResponseEntity<PageResponse<AppointmentResponse>> myAppointments(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("bookingTime").descending());
        return ResponseEntity.ok(appointmentService.getMyAppointments(principal.getId(), status, pageable));
    }

    @GetMapping("/api/provider/appointments")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "Get logged-in provider's appointments (paginated)")
    public ResponseEntity<PageResponse<AppointmentResponse>> providerAppointments(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("bookingTime").descending());
        return ResponseEntity.ok(appointmentService.getProviderAppointments(principal.getId(), status, pageable));
    }

    @PatchMapping("/api/appointments/{id}/cancel")
    @Operation(summary = "Cancel a BOOKED appointment and release the slot if in the future")
    public ResponseEntity<AppointmentResponse> cancel(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelAppointmentRequest request
    ) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(
                appointmentService.cancelAppointment(id, principal.getId(), principal.getRole(), reason)
        );
    }

    @PatchMapping("/api/appointments/{id}/reschedule")
    @Operation(summary = "Atomically reschedule a BOOKED appointment to another slot of the same provider")
    public ResponseEntity<AppointmentResponse> reschedule(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody RescheduleAppointmentRequest request
    ) {
        return ResponseEntity.ok(
                appointmentService.rescheduleAppointment(id, principal.getId(), principal.getRole(), request.getNewSlotId())
        );
    }

    @PatchMapping("/api/appointments/{id}/complete")
    @PreAuthorize("hasAnyRole('SERVICE_PROVIDER','ADMIN')")
    @Operation(summary = "Mark a BOOKED appointment as COMPLETED")
    public ResponseEntity<AppointmentResponse> complete(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                appointmentService.completeAppointment(id, principal.getId(), principal.getRole())
        );
    }
}
