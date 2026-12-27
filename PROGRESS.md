# SlotSync — Saved Progress & Resume Notes

**Last Updated:** 2026-12-26

## Current Status
The full **SlotSync** modular monolith is implemented, compiled, built, and verified across all 11 phases:

- **Backend:** Java 21, Spring Boot 3.4.5, Spring Data JPA, Spring Security + JWT (BCrypt), Validation, OpenAPI/Swagger, Spring AMQP (RabbitMQ), Spring Scheduler.
- **Database:** MySQL 8/InnoDB (`slotsync_db`) with 8 tables + generated column `appointments.active_slot_id` & unique index `uk_appointments_active_slot` (prevents double booking while allowing re-booking after cancellation).
- **Messaging:** RabbitMQ 4.4.2 running locally via Homebrew with Transactional Outbox Pattern (`outbox_events` → `OutboxPublisherScheduler` → topic/fanout/direct retry/DLQ exchanges → idempotent manual-ack consumers via `processed_messages`).
- **Frontend:** React (Vite), React Router, Axios, Context API (`AuthContext`), protected role-based routes, responsive healthcare UI.
- **Testing & Docs:** 13/13 backend tests passing (including live MySQL 10-thread `ConcurrentBookingIntegrationTest`), frontend production build passing, `docs/ER_DIAGRAM.md`, `docs/SlotSync.postman_collection.json`, and `README.md`.

## Recent Updates (Session Fixes & Enhancements)
1. **CORS fix (`application.yml`):** Added `http://localhost:5174`, `http://127.0.0.1:5174`, `http://localhost:5175`, and `http://127.0.0.1:5175` to `app.cors.allowed-origins` so registration/login work when Vite falls back from port `5173`.
2. **Real-world 2-step booking flow:**
   - Added `reference_code` (unique, e.g. `SS-YYYYMMDD-XXXXXX`), `reason_for_visit`, and `notes` to `Appointment`, `AppointmentDtos`, `AppointmentService`, and `AppointmentController`.
   - Upgraded `ProviderDetailPage.jsx` with a **Review & Booking Formalities Modal** (visit reason, optional symptoms/notes, payment preference, required cancellation policy checkbox) and a **Confirmation Receipt Modal**.
   - Updated `PatientDashboardPage.jsx` and `ProviderDashboardPage.jsx` to display booking reference codes and visit reasons/notes.

## Local Services & Demo Accounts
- **MySQL & RabbitMQ:** Installed and started via Homebrew (`brew services list`).
- **Demo Logins (seeded automatically):**
  - Patient: `patient@slotsync.com` / `Patient@123`
  - Provider: `priya@slotsync.com` / `Provider@123` (also `rohan@slotsync.com`, `ananya@slotsync.com`)
  - Admin: `admin@slotsync.com` / `Admin@123`

## How to Resume Tomorrow
```bash
# Verify local services are running
brew services list

# Terminal 1 — Backend (http://localhost:8080, Swagger: /swagger-ui.html)
export JAVA_HOME="/opt/homebrew/opt/openjdk@21"
export PATH="$JAVA_HOME/bin:$PATH"
export DB_PASSWORD="<your-mysql-root-password>"
cd /Users/nihaladitya/Desktop/SlotSync/slotsync-backend
mvn spring-boot:run

# Terminal 2 — Frontend (http://localhost:5173 or 5174)
cd /Users/nihaladitya/Desktop/SlotSync/slotsync-frontend
npm run dev
```

## Pending / Next Tomorrow
- Add the new specifications you want to specify.
- Optional ideas: MockMvc security tests, live RabbitMQ retry/DLQ integration test, email integration, slot duration/bulk generation, and resume/interview prep walkthrough (Phases 5–11).
