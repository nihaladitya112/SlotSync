package com.slotsync.integration;

import com.slotsync.entity.*;
import com.slotsync.repository.AppointmentRepository;
import com.slotsync.repository.AppointmentSlotRepository;
import com.slotsync.repository.ProviderProfileRepository;
import com.slotsync.repository.UserRepository;
import com.slotsync.service.AppointmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Real MySQL InnoDB concurrency integration test.
 * Verifies that when 10 patients simultaneously attempt to book the exact same slot,
 * ONLY 1 succeeds and 9 are rejected (no double booking).
 *
 * Run with:
 *   DB_PASSWORD=<your_mysql_root_password> mvn test -Dtest=ConcurrentBookingIntegrationTest
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.messaging.enabled=false"
})
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class ConcurrentBookingIntegrationTest {

    @Autowired private AppointmentService appointmentService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private AppointmentSlotRepository slotRepository;
    @Autowired private AppointmentRepository appointmentRepository;

    @Test
    void tenConcurrentBookingsOnSameSlot_onlyOneSucceeds_andRebookAfterCancelWorks() throws Exception {
        String suffix = String.valueOf(System.nanoTime());

        User providerUser = userRepository.save(User.builder()
                .name("Dr. Concurrency").email("prov-" + suffix + "@test.com")
                .password("encoded").role(Role.SERVICE_PROVIDER).enabled(true).build());

        ProviderProfile provider = providerProfileRepository.save(ProviderProfile.builder()
                .user(providerUser).specialization("General").qualification("MD")
                .experience(5).consultationFee(new BigDecimal("500.00")).active(true).build());

        AppointmentSlot slot = slotRepository.save(AppointmentSlot.builder()
                .provider(provider)
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusMinutes(30))
                .status(SlotStatus.AVAILABLE).build());

        int threadCount = 10;
        List<User> patients = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            patients.add(userRepository.save(User.builder()
                    .name("Patient " + i)
                    .email("p" + i + "-" + suffix + "@test.com")
                    .password("encoded").role(Role.USER).enabled(true).build()));
        }

        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        AtomicInteger winningAppointmentId = new AtomicInteger(-1);

        for (User patient : patients) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    var resp = appointmentService.bookAppointment(patient.getId(), slot.getId());
                    successCount.incrementAndGet();
                    winningAppointmentId.set(resp.getId().intValue());
                } catch (Exception ex) {
                    failureCount.incrementAndGet();
                }
            });
        }

        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        pool.shutdown();
        pool.awaitTermination(20, TimeUnit.SECONDS);

        assertEquals(1, successCount.get(), "Exactly ONE concurrent booking must succeed");
        assertEquals(threadCount - 1, failureCount.get(), "All other concurrent bookings must fail");

        // Verify cancelling frees the slot and allows re-booking (generated column active_slot_id!)
        long apptId = winningAppointmentId.get();
        appointmentService.cancelAppointment(apptId, patients.get(0).getId(), Role.ADMIN, "Test cancel");
        var rebooked = appointmentService.bookAppointment(patients.get(0).getId(), slot.getId());
        assertEquals(AppointmentStatus.BOOKED, rebooked.getStatus());
    }
}
