package com.slotsync.repository;

import com.slotsync.entity.Appointment;
import com.slotsync.entity.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.patient p
            JOIN FETCH a.slot s
            JOIN FETCH s.provider pr
            JOIN FETCH pr.user pu
            WHERE a.id = :id
            """)
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT a FROM Appointment a
            JOIN a.slot s
            WHERE a.patient.id = :patientId
              AND (:status IS NULL OR a.status = :status)
            """)
    Page<Appointment> findByPatientIdAndStatus(
            @Param("patientId") Long patientId,
            @Param("status") AppointmentStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT a FROM Appointment a
            JOIN a.slot s
            WHERE s.provider.user.id = :providerUserId
              AND (:status IS NULL OR a.status = :status)
            """)
    Page<Appointment> findByProviderUserIdAndStatus(
            @Param("providerUserId") Long providerUserId,
            @Param("status") AppointmentStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT a FROM Appointment a
            WHERE (:status IS NULL OR a.status = :status)
            """)
    Page<Appointment> findAllByStatus(
            @Param("status") AppointmentStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT a FROM Appointment a
            JOIN FETCH a.patient p
            JOIN FETCH a.slot s
            JOIN FETCH s.provider pr
            JOIN FETCH pr.user pu
            WHERE a.status = 'BOOKED'
              AND a.reminderSent = false
              AND s.startTime BETWEEN :from AND :to
            """)
    List<Appointment> findUpcomingAppointmentsNeedingReminder(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    long countByStatus(AppointmentStatus status);
}
