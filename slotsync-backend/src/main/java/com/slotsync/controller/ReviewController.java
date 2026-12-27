package com.slotsync.controller;

import com.slotsync.dto.ReviewDtos.CreateReviewRequest;
import com.slotsync.dto.ReviewDtos.ProviderReviewsSummary;
import com.slotsync.dto.ReviewDtos.ReviewResponse;
import com.slotsync.security.CustomUserDetails;
import com.slotsync.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Post-visit ratings and reviews for completed appointments")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping("/api/appointments/{appointmentId}/review")
    @Operation(summary = "Submit a rating (1-5) and optional review for a completed appointment")
    public ResponseEntity<ReviewResponse> submitReview(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long appointmentId,
            @Valid @RequestBody CreateReviewRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.createReview(appointmentId, principal.getId(), request));
    }

    @GetMapping("/api/providers/{providerId}/reviews")
    @Operation(summary = "Get reviews and average rating for a provider (public)")
    public ResponseEntity<ProviderReviewsSummary> getProviderReviews(@PathVariable Long providerId) {
        return ResponseEntity.ok(reviewService.getProviderReviews(providerId));
    }

    @GetMapping("/api/reviews/my-appointment-ids")
    @Operation(summary = "Get IDs of appointments already reviewed by the logged-in patient")
    public ResponseEntity<List<Long>> myReviewedIds(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(reviewService.getMyReviewedAppointmentIds(principal.getId()));
    }
}
