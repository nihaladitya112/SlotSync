-- SlotSync Database Initialization Script (MySQL 8.0+ / InnoDB)
CREATE DATABASE IF NOT EXISTS slotsync_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE slotsync_db;

-- Optional note:
-- Hibernate manages base tables via ddl-auto: update, and the generated column
-- `active_slot_id` on `appointments` ensures ONLY ONE non-cancelled appointment
-- can exist per slot while allowing a cancelled slot to be re-booked!
-- (See DatabaseConstraintInitializer.java for automatic idempotent creation.)
