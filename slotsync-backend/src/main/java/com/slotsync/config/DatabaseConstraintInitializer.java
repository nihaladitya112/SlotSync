package com.slotsync.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ensures the MySQL 8 stored generated column `active_slot_id` and its unique index
 * exist on `appointments`, guaranteeing at most one non-cancelled appointment per slot
 * while still allowing a cancelled slot to be re-booked.
 */
@Component
@Order(1)
@RequiredArgsConstructor
@Slf4j
public class DatabaseConstraintInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureActiveSlotGeneratedColumn();
    }

    private void ensureActiveSlotGeneratedColumn() {
        Integer colCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'appointments'
                  AND COLUMN_NAME = 'active_slot_id'
                """,
                Integer.class
        );

        if (colCount == null || colCount == 0) {
            jdbcTemplate.execute(
                    """
                    ALTER TABLE appointments
                    ADD COLUMN active_slot_id BIGINT
                    GENERATED ALWAYS AS (
                        CASE WHEN status <> 'CANCELLED' THEN slot_id ELSE NULL END
                    ) STORED
                    """
            );
            log.info("Added generated column `appointments.active_slot_id`");
        }

        Integer idxCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'appointments'
                  AND INDEX_NAME = 'uk_appointments_active_slot'
                """,
                Integer.class
        );

        if (idxCount == null || idxCount == 0) {
            jdbcTemplate.execute(
                    "ALTER TABLE appointments ADD UNIQUE INDEX uk_appointments_active_slot (active_slot_id)"
            );
            log.info("Added unique index `uk_appointments_active_slot` on `appointments(active_slot_id)`");
        }
    }
}
