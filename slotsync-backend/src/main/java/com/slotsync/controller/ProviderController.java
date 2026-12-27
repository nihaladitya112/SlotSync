package com.slotsync.controller;

import com.slotsync.dto.PageResponse;
import com.slotsync.dto.ProviderDtos.ProviderProfileRequest;
import com.slotsync.dto.ProviderDtos.ProviderResponse;
import com.slotsync.dto.SlotDtos.BulkSlotRequest;
import com.slotsync.dto.SlotDtos.BulkSlotResponse;
import com.slotsync.dto.SlotDtos.CreateSlotRequest;
import com.slotsync.dto.SlotDtos.SlotResponse;
import com.slotsync.dto.SlotDtos.UpdateSlotRequest;
import com.slotsync.security.CustomUserDetails;
import com.slotsync.service.ProviderService;
import com.slotsync.service.SlotService;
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

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Providers & Slots", description = "Discover providers and manage provider profiles and slots")
public class ProviderController {

    private final ProviderService providerService;
    private final SlotService slotService;

    @GetMapping("/api/providers")
    @Operation(summary = "Browse and search active service providers (paginated)")
    public ResponseEntity<PageResponse<ProviderResponse>> listProviders(
            @RequestParam(required = false) String specialization,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction
    ) {
        Sort sort = "desc".equalsIgnoreCase(direction)
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), sort);
        return ResponseEntity.ok(providerService.searchProviders(specialization, search, pageable));
    }

    @GetMapping("/api/providers/{id}")
    @Operation(summary = "Get a provider profile by ID")
    public ResponseEntity<ProviderResponse> getProvider(@PathVariable Long id) {
        return ResponseEntity.ok(providerService.getProviderById(id));
    }

    @GetMapping("/api/providers/{id}/slots")
    @Operation(summary = "List upcoming available appointment slots for a provider")
    public ResponseEntity<List<SlotResponse>> getProviderAvailableSlots(@PathVariable Long id) {
        return ResponseEntity.ok(slotService.getAvailableSlotsForProvider(id));
    }

    @GetMapping("/api/provider/profile")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "Get logged-in provider's own profile")
    public ResponseEntity<ProviderResponse> getMyProfile(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(providerService.getMyProfile(principal.getId()));
    }

    @PutMapping("/api/provider/profile")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "Create or update logged-in provider's own profile")
    public ResponseEntity<ProviderResponse> updateMyProfile(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody ProviderProfileRequest request
    ) {
        return ResponseEntity.ok(providerService.upsertMyProfile(principal.getId(), request));
    }

    @PostMapping("/api/provider/slots")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "Create a new available appointment slot")
    public ResponseEntity<SlotResponse> createSlot(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody CreateSlotRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(slotService.createSlot(principal.getId(), request));
    }

    @PostMapping("/api/provider/slots/bulk")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "Generate recurring appointment slots in bulk across a date range")
    public ResponseEntity<BulkSlotResponse> generateBulkSlots(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody BulkSlotRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(slotService.generateBulkSlots(principal.getId(), request));
    }

    @GetMapping("/api/provider/slots")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "List all slots belonging to the logged-in provider")
    public ResponseEntity<List<SlotResponse>> getMySlots(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(slotService.getMySlots(principal.getId()));
    }

    @PutMapping("/api/provider/slots/{id}")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(summary = "Update or block an unbooked slot owned by the logged-in provider")
    public ResponseEntity<SlotResponse> updateSlot(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateSlotRequest request
    ) {
        return ResponseEntity.ok(slotService.updateSlot(principal.getId(), id, request));
    }
}
