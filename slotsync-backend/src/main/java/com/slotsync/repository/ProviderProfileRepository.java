package com.slotsync.repository;

import com.slotsync.entity.ProviderProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProviderProfileRepository extends JpaRepository<ProviderProfile, Long> {

    Optional<ProviderProfile> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    @Query("""
            SELECT p FROM ProviderProfile p
            JOIN FETCH p.user u
            WHERE p.active = true
              AND u.enabled = true
              AND (:specialization IS NULL OR LOWER(p.specialization) LIKE LOWER(CONCAT('%', :specialization, '%')))
              AND (:search IS NULL
                   OR LOWER(u.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.specialization) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.qualification) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<ProviderProfile> searchActiveProviders(
            @Param("specialization") String specialization,
            @Param("search") String search,
            Pageable pageable
    );
}
