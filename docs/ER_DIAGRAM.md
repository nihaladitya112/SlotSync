# SlotSync — Database ER Diagram

## Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o| PROVIDER_PROFILES : "has profile (SERVICE_PROVIDER)"
    USERS ||--o{ APPOINTMENTS : "books (PATIENT)"
    USERS ||--o{ NOTIFICATIONS : "receives"
    PROVIDER_PROFILES ||--o{ APPOINTMENT_SLOTS : "offers"
    APPOINTMENT_SLOTS ||--o{ APPOINTMENTS : "booked by (max 1 active)"
    APPOINTMENTS ||--o{ NOTIFICATIONS : "triggers"
    APPOINTMENTS ||--o{ AUDIT_LOGS : "recorded in"

    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar password
        varchar role "USER | SERVICE_PROVIDER | ADMIN"
        boolean enabled
        datetime created_at
    }

    PROVIDER_PROFILES {
        bigint id PK
        bigint user_id FK, UK
        varchar specialization
        varchar qualification
        int experience
        decimal consultation_fee
        text description
        boolean active
        datetime created_at
    }

    APPOINTMENT_SLOTS {
        bigint id PK
        bigint provider_id FK
        datetime start_time
        datetime end_time
        varchar status "AVAILABLE | BOOKED | BLOCKED"
        datetime created_at
    }

    APPOINTMENTS {
        bigint id PK
        bigint patient_id FK
        bigint slot_id FK
        varchar status "BOOKED | COMPLETED | CANCELLED"
        datetime booking_time
        varchar cancellation_reason
        boolean reminder_sent
        bigint active_slot_id UK "MySQL generated column: slot_id if status <> CANCELLED else NULL"
    }

    OUTBOX_EVENTS {
        bigint id PK
        varchar event_id UK "UUID for consumer idempotency"
        varchar aggregate_type
        bigint aggregate_id
        varchar event_type
        json payload
        varchar status "PENDING | PUBLISHED | FAILED"
        datetime created_at
        datetime published_at
        int retry_count
        varchar last_error
    }

    PROCESSED_MESSAGES {
        bigint id PK
        varchar message_id UK "UUID from RabbitMQ event"
        varchar consumer_name
        datetime processed_at
    }

    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        bigint appointment_id FK
        varchar type "BOOKING_CONFIRMATION | CANCELLATION | REMINDER"
        varchar title
        text message
        boolean is_read
        datetime created_at
    }

    AUDIT_LOGS {
        bigint id PK
        bigint appointment_id
        bigint actor_id
        varchar action
        text details
        datetime created_at
    }
```

## Concurrency & Uniqueness Guarantee on `appointments`

If you placed a plain `UNIQUE(slot_id)` constraint on `appointments`, a patient who cancelled an appointment would permanently block that slot from ever being re-booked.

Instead, SlotSync uses a **MySQL 8 stored generated column**:

```sql
ALTER TABLE appointments
  ADD COLUMN active_slot_id BIGINT
  GENERATED ALWAYS AS (
    CASE WHEN status <> 'CANCELLED' THEN slot_id ELSE NULL END
  ) STORED,
  ADD UNIQUE INDEX uk_appointments_active_slot (active_slot_id);
```

Because MySQL allows multiple `NULL` values in a `UNIQUE` index:
- Any number of `CANCELLED` rows can exist for the same `slot_id` (since `active_slot_id` is `NULL`).
- At most **one** non-cancelled (`BOOKED` or `COMPLETED`) appointment can exist for a given `slot_id`.
- Combined with `@Transactional` and `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE` on `appointment_slots`), double booking is impossible both at the application level and the database level.
