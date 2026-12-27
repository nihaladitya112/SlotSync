# SlotSync — Appointment Booking and Scheduling System

A full-stack, concurrency-safe healthcare appointment booking platform built as a **Modular Monolith** with **Java 21**, **Spring Boot 3.4**, **MySQL 8 (InnoDB)**, **RabbitMQ**, and **React (Vite)**.

---

## Key Architecture Highlights

1. **Instant, Concurrency-Safe Synchronous Booking**
   - `@Transactional` (MySQL InnoDB ACID boundary)
   - `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE` on `appointment_slots`)
   - MySQL 8 stored generated column `active_slot_id` + `UNIQUE INDEX uk_appointments_active_slot`:
     ```sql
     ALTER TABLE appointments
       ADD COLUMN active_slot_id BIGINT
       GENERATED ALWAYS AS (
         CASE WHEN status <> 'CANCELLED' THEN slot_id ELSE NULL END
       ) STORED,
       ADD UNIQUE INDEX uk_appointments_active_slot (active_slot_id);
     ```
     Allows unlimited `CANCELLED` rows while guaranteeing **at most 1 non-cancelled appointment per slot** — so cancelled slots can be re-booked safely.

2. **Reliable Asynchronous Messaging (RabbitMQ + Transactional Outbox Pattern)**
   - **Outbox Pattern**: Booking saves the `Appointment` and `OutboxEvent` inside the *same* DB transaction. `OutboxPublisherScheduler` relays pending events to RabbitMQ with retries.
   - **Topic Exchange** (`slotsync.events.topic`): Routes `appointment.created`, `appointment.cancelled`, `appointment.completed`, `appointment.reminder`, and wildcard `appointment.*` → `appointment.audit.queue`.
   - **Fanout Exchange** (`slotsync.cancellation.fanout`): Broadcasts cancellations independently to both patient and provider notification queues.
   - **Direct Exchanges** (`slotsync.retry.direct` & `slotsync.dlx.direct`): TTL-based retries and dead-letter queue (`appointment.dlq`).
   - **Manual Ack + Idempotency**: Every consumer acknowledges manually and deduplicates via `processed_messages`.

3. **Security & Role-Based Access Control**
   - Stateless JWT authentication (`jjwt 0.12.6`) + BCrypt password hashing.
   - Roles: `USER` (Patient), `SERVICE_PROVIDER`, `ADMIN`.
   - Ownership validation on slots, appointments, and notifications.

---

## Local Setup (macOS Apple Silicon — No Docker)

### 1. Create MySQL database
```bash
mysql -u root -p < slotsync-backend/sql/init.sql
```

### 2. Install & start RabbitMQ (optional for Phase 7 async features)
```bash
brew install rabbitmq
brew services start rabbitmq
```
Management UI: `http://localhost:15672` (`guest` / `guest`).

### 3. Run Spring Boot Backend
```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@21"
export PATH="$JAVA_HOME/bin:$PATH"
export DB_PASSWORD="<your-mysql-root-password>"

cd slotsync-backend
mvn spring-boot:run
```
- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`

> To run without RabbitMQ started yet, pass `RABBITMQ_ENABLED=false`.

### 4. Run React Frontend
```bash
cd slotsync-frontend
npm install
npm run dev
```
- UI: `http://localhost:5173`

### 5. Demo Accounts (Seeded Automatically on First Run)
| Role | Email | Password |
| :--- | :--- | :--- |
| Admin | `admin@slotsync.com` | `Admin@123` |
| Patient | `patient@slotsync.com` | `Patient@123` |
| Provider (Cardiology) | `priya@slotsync.com` | `Provider@123` |
| Provider (Dermatology) | `rohan@slotsync.com` | `Provider@123` |
| Provider (Pediatrics) | `ananya@slotsync.com` | `Provider@123` |

---

## Running Tests

### Unit Tests (No DB required)
```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@21"
cd slotsync-backend
mvn test
```

### Real MySQL Concurrency Integration Test (10 simultaneous threads)
```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@21"
export DB_PASSWORD="<your-mysql-root-password>"
cd slotsync-backend
mvn test -Dtest=ConcurrentBookingIntegrationTest
```

---

## Documentation
- ER Diagram & Generated Column Details: [`docs/ER_DIAGRAM.md`](docs/ER_DIAGRAM.md)
- Postman Collection: [`docs/SlotSync.postman_collection.json`](docs/SlotSync.postman_collection.json)
