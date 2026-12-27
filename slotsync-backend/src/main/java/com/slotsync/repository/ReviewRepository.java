package com.slotsync.repository;

import com.slotsync.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    @Query("""
            SELECT r FROM Review r
            JOIN FETCH r.patient
            WHERE r.provider.id = :providerId
            ORDER BY r.createdAt DESC
            """)
    List<Review> findByProviderIdWithPatientOrderByCreatedAtDesc(@Param("providerId") Long providerId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.provider.id = :providerId")
    Double findAverageRatingByProviderId(@Param("providerId") Long providerId);

    long countByProviderId(Long providerId);

    @Query("SELECT r.appointment.id FROM Review r WHERE r.patient.id = :patientId")
    List<Long> findReviewedAppointmentIdsByPatientId(@Param("patientId") Long patientId);
}
