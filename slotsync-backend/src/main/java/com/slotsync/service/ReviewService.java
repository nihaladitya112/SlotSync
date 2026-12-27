package com.slotsync.service;

import com.slotsync.dto.ReviewDtos.CreateReviewRequest;
import com.slotsync.dto.ReviewDtos.ProviderReviewsSummary;
import com.slotsync.dto.ReviewDtos.ReviewResponse;
import com.slotsync.entity.Appointment;
import com.slotsync.entity.AppointmentStatus;
import com.slotsync.entity.Review;
import com.slotsync.exception.ConflictException;
import com.slotsync.exception.ForbiddenException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.repository.AppointmentRepository;
import com.slotsync.repository.ProviderProfileRepository;
import com.slotsync.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final AppointmentRepository appointmentRepository;
    private final ProviderProfileRepository providerProfileRepository;

    @Transactional
    public ReviewResponse createReview(Long appointmentId, Long patientId, CreateReviewRequest request) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        if (!appointment.getPatient().getId().equals(patientId)) {
            throw new ForbiddenException("Only the patient who attended this appointment can submit a review");
        }
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new ConflictException("Only COMPLETED appointments can be reviewed");
        }
        if (reviewRepository.existsByAppointmentId(appointmentId)) {
            throw new ConflictException("You have already submitted a review for this appointment");
        }

        String comment = request.getComment() == null ? null : request.getComment().trim();
        if (comment != null && comment.isEmpty()) comment = null;

        Review saved = reviewRepository.save(Review.builder()
                .appointment(appointment)
                .patient(appointment.getPatient())
                .provider(appointment.getSlot().getProvider())
                .rating(request.getRating())
                .comment(comment)
                .build());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ProviderReviewsSummary getProviderReviews(Long providerId) {
        if (!providerProfileRepository.existsById(providerId)) {
            throw new ResourceNotFoundException("Provider not found with id: " + providerId);
        }
        List<ReviewResponse> reviews = reviewRepository
                .findByProviderIdWithPatientOrderByCreatedAtDesc(providerId)
                .stream()
                .map(ReviewService::toResponse)
                .toList();
        Double avg = reviewRepository.findAverageRatingByProviderId(providerId);
        long count = reviewRepository.countByProviderId(providerId);
        return ProviderReviewsSummary.builder()
                .providerId(providerId)
                .averageRating(avg == null ? 0.0 : Math.round(avg * 10.0) / 10.0)
                .totalReviews(count)
                .reviews(reviews)
                .build();
    }

    @Transactional(readOnly = true)
    public List<Long> getMyReviewedAppointmentIds(Long patientId) {
        return reviewRepository.findReviewedAppointmentIdsByPatientId(patientId);
    }

    public static ReviewResponse toResponse(Review r) {
        return ReviewResponse.builder()
                .id(r.getId())
                .appointmentId(r.getAppointment().getId())
                .patientId(r.getPatient().getId())
                .patientName(r.getPatient().getName())
                .providerId(r.getProvider().getId())
                .rating(r.getRating())
                .comment(r.getComment())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
