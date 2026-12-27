package com.slotsync.service;

import com.slotsync.dto.AdminDashboardDto;
import com.slotsync.dto.AuditLogDto;
import com.slotsync.dto.AuthDtos.UserResponse;
import com.slotsync.dto.PageResponse;
import com.slotsync.entity.AppointmentStatus;
import com.slotsync.entity.OutboxStatus;
import com.slotsync.entity.ProviderProfile;
import com.slotsync.entity.Role;
import com.slotsync.entity.User;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final AppointmentRepository appointmentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public AdminDashboardDto getDashboardStats() {
        return AdminDashboardDto.builder()
                .totalUsers(userRepository.count())
                .totalPatients(userRepository.countByRole(Role.USER))
                .totalProviders(providerProfileRepository.count())
                .totalAppointments(appointmentRepository.count())
                .bookedAppointments(appointmentRepository.countByStatus(AppointmentStatus.BOOKED))
                .completedAppointments(appointmentRepository.countByStatus(AppointmentStatus.COMPLETED))
                .cancelledAppointments(appointmentRepository.countByStatus(AppointmentStatus.CANCELLED))
                .pendingOutboxEvents(outboxEventRepository.countByStatus(OutboxStatus.PENDING))
                .publishedOutboxEvents(outboxEventRepository.countByStatus(OutboxStatus.PUBLISHED))
                .failedOutboxEvents(outboxEventRepository.countByStatus(OutboxStatus.FAILED))
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(Role role, Pageable pageable) {
        Page<User> users = role == null
                ? userRepository.findAll(pageable)
                : userRepository.findByRole(role, pageable);
        Page<UserResponse> mapped = users.map(u -> {
            Long profileId = providerProfileRepository.findByUserId(u.getId())
                    .map(ProviderProfile::getId)
                    .orElse(null);
            return AuthService.toUserResponse(u, profileId);
        });
        return PageResponse.from(mapped);
    }

    @Transactional
    public UserResponse setUserEnabled(Long userId, boolean enabled) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        user.setEnabled(enabled);
        User saved = userRepository.save(user);
        Long profileId = providerProfileRepository.findByUserId(saved.getId())
                .map(ProviderProfile::getId)
                .orElse(null);
        return AuthService.toUserResponse(saved, profileId);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> listAuditLogs(Long appointmentId, Pageable pageable) {
        Page<AuditLogDto> page = (appointmentId == null
                ? auditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                : auditLogRepository.findByAppointmentIdOrderByCreatedAtDesc(appointmentId, pageable))
                .map(log -> AuditLogDto.builder()
                        .id(log.getId())
                        .appointmentId(log.getAppointmentId())
                        .actorId(log.getActorId())
                        .action(log.getAction())
                        .details(log.getDetails())
                        .createdAt(log.getCreatedAt())
                        .build());
        return PageResponse.from(page);
    }
}
