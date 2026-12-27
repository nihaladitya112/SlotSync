package com.slotsync.repository;

import com.slotsync.entity.WaitlistEntry;
import com.slotsync.entity.WaitlistStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {

    boolean existsByPatientIdAndProviderIdAndStatus(Long patientId, Long providerId, WaitlistStatus status);

    Optional<WaitlistEntry> findByPatientIdAndProviderIdAndStatus(Long patientId, Long providerId, WaitlistStatus status);

    @Query("""
            SELECT w FROM WaitlistEntry w
            JOIN FETCH w.patient
            JOIN FETCH w.provider p
            JOIN FETCH p.user
            WHERE w.provider.id = :providerId AND w.status = :status
            ORDER BY w.createdAt ASC
            """)
    List<WaitlistEntry> findByProviderIdAndStatusOrderByCreatedAtAsc(
            @Param("providerId") Long providerId,
            @Param("status") WaitlistStatus status
    );

    @Query("""
            SELECT w FROM WaitlistEntry w
            JOIN FETCH w.provider p
            JOIN FETCH p.user
            WHERE w.patient.id = :patientId AND w.status IN :statuses
            ORDER BY w.createdAt DESC
            """)
    List<WaitlistEntry> findByPatientIdAndStatusInOrderByCreatedAtDesc(
            @Param("patientId") Long patientId,
            @Param("statuses") List<WaitlistStatus> statuses
    );
}
