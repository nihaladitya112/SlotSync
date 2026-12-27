package com.slotsync.controller;

import com.slotsync.dto.AdminDashboardDto;
import com.slotsync.dto.AppointmentDtos.AppointmentResponse;
import com.slotsync.dto.AuditLogDto;
import com.slotsync.dto.AuthDtos.UserResponse;
import com.slotsync.dto.PageResponse;
import com.slotsync.dto.ProviderDtos.ProviderResponse;
import com.slotsync.entity.AppointmentStatus;
import com.slotsync.entity.Role;
import com.slotsync.service.AdminService;
import com.slotsync.service.AppointmentService;
import com.slotsync.service.ProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Platform monitoring, user management, provider activation, and audit logs")
public class AdminController {

    private final AdminService adminService;
    private final ProviderService providerService;
    private final AppointmentService appointmentService;

    @GetMapping("/dashboard")
    @Operation(summary = "Platform overview metrics including outbox event counters")
    public ResponseEntity<AdminDashboardDto> dashboard() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    @GetMapping("/users")
    @Operation(summary = "List users (paginated, optional role filter)")
    public ResponseEntity<PageResponse<UserResponse>> users(
            @RequestParam(required = false) Role role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());
        return ResponseEntity.ok(adminService.listUsers(role, pageable));
    }

    @PatchMapping("/users/{id}/status")
    @Operation(summary = "Enable or disable a user account")
    public ResponseEntity<UserResponse> toggleUser(@PathVariable Long id, @RequestParam boolean enabled) {
        return ResponseEntity.ok(adminService.setUserEnabled(id, enabled));
    }

    @GetMapping("/providers")
    @Operation(summary = "List all service providers (including inactive)")
    public ResponseEntity<PageResponse<ProviderResponse>> providers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());
        return ResponseEntity.ok(providerService.listAllProviders(pageable));
    }

    @PatchMapping("/providers/{id}/status")
    @Operation(summary = "Activate or deactivate a service provider")
    public ResponseEntity<ProviderResponse> toggleProvider(@PathVariable Long id, @RequestParam boolean active) {
        return ResponseEntity.ok(providerService.setProviderActive(id, active));
    }

    @GetMapping("/appointments")
    @Operation(summary = "View all appointments across the platform")
    public ResponseEntity<PageResponse<AppointmentResponse>> appointments(
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("bookingTime").descending());
        return ResponseEntity.ok(appointmentService.getAllAppointments(status, pageable));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "View asynchronous RabbitMQ audit logs")
    public ResponseEntity<PageResponse<AuditLogDto>> auditLogs(
            @RequestParam(required = false) Long appointmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 50));
        return ResponseEntity.ok(adminService.listAuditLogs(appointmentId, pageable));
    }
}
