package com.slotsync.repository;

import com.slotsync.entity.AppointmentSlot;
import com.slotsync.entity.SlotStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentSlotRepository extends JpaRepository<AppointmentSlot, Long> {

    /**
     * Acquires a MySQL InnoDB row-level exclusive lock (SELECT ... FOR UPDATE)
     * on the slot row so concurrent booking requests serialize on this row.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AppointmentSlot s WHERE s.id = :id")
    Optional<AppointmentSlot> findByIdForUpdate(@Param("id") Long id);

    List<AppointmentSlot> findByProviderIdAndStatusAndStartTimeAfterOrderByStartTimeAsc(
            Long providerId, SlotStatus status, LocalDateTime after
    );

    List<AppointmentSlot> findByProviderIdOrderByStartTimeAsc(Long providerId);

    @Query("""
            SELECT COUNT(s) > 0 FROM AppointmentSlot s
            WHERE s.provider.id = :providerId
              AND s.status <> :excludedStatus
              AND s.startTime < :endTime
              AND s.endTime > :startTime
            """)
    boolean existsOverlappingSlot(
            @Param("providerId") Long providerId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("excludedStatus") SlotStatus excludedStatus
    );

    @Query("""
            SELECT COUNT(s) > 0 FROM AppointmentSlot s
            WHERE s.provider.id = :providerId
              AND s.id <> :slotId
              AND s.status <> :excludedStatus
              AND s.startTime < :endTime
              AND s.endTime > :startTime
            """)
    boolean existsOverlappingSlotExcludingId(
            @Param("providerId") Long providerId,
            @Param("slotId") Long slotId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("excludedStatus") SlotStatus excludedStatus
    );
}
