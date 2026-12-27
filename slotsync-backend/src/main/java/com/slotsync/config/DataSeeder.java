package com.slotsync.config;

import com.slotsync.entity.*;
import com.slotsync.repository.AppointmentSlotRepository;
import com.slotsync.repository.ProviderProfileRepository;
import com.slotsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Component
@Order(2)
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final AppointmentSlotRepository slotRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }

        // Seed Admin
        userRepository.save(User.builder()
                .name("Platform Admin")
                .email("admin@slotsync.com")
                .password(passwordEncoder.encode("Admin@123"))
                .role(Role.ADMIN)
                .enabled(true)
                .build());

        // Seed Sample Patient
        userRepository.save(User.builder()
                .name("Aarav Sharma")
                .email("patient@slotsync.com")
                .password(passwordEncoder.encode("Patient@123"))
                .role(Role.USER)
                .enabled(true)
                .build());

        // Seed Service Providers + Future Slots
        seedProvider("Dr. Priya Nair", "priya@slotsync.com", "Cardiology", "MD, DM Cardiology", 12,
                new BigDecimal("1200.00"), "Preventive cardiology, ECG interpretation, and hypertension care.");
        seedProvider("Dr. Rohan Mehta", "rohan@slotsync.com", "Dermatology", "MBBS, MD Dermatology", 8,
                new BigDecimal("800.00"), "Clinical dermatology, allergy management, and skin diagnostics.");
        seedProvider("Dr. Ananya Rao", "ananya@slotsync.com", "Pediatrics", "MBBS, DCH Pediatrics", 10,
                new BigDecimal("900.00"), "Newborn wellness, immunizations, and adolescent health.");

        log.info("Seeded SlotSync demo accounts (admin@slotsync.com / Admin@123, patient@slotsync.com / Patient@123, priya@slotsync.com / Provider@123)");
    }

    private void seedProvider(String name, String email, String specialization, String qualification,
                              int experience, BigDecimal fee, String description) {
        User user = userRepository.save(User.builder()
                .name(name)
                .email(email)
                .password(passwordEncoder.encode("Provider@123"))
                .role(Role.SERVICE_PROVIDER)
                .enabled(true)
                .build());

        ProviderProfile profile = providerProfileRepository.save(ProviderProfile.builder()
                .user(user)
                .specialization(specialization)
                .qualification(qualification)
                .experience(experience)
                .consultationFee(fee)
                .description(description)
                .active(true)
                .build());

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        for (int day = 0; day < 3; day++) {
            LocalDate date = tomorrow.plusDays(day);
            for (int hour : new int[]{9, 10, 11, 14, 15, 16}) {
                LocalDateTime start = LocalDateTime.of(date, LocalTime.of(hour, 0));
                slotRepository.save(AppointmentSlot.builder()
                        .provider(profile)
                        .startTime(start)
                        .endTime(start.plusMinutes(45))
                        .status(SlotStatus.AVAILABLE)
                        .build());
            }
        }
    }
}
