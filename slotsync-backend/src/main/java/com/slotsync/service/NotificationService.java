package com.slotsync.service;

import com.slotsync.dto.NotificationDto;
import com.slotsync.dto.PageResponse;
import com.slotsync.entity.Notification;
import com.slotsync.exception.ForbiddenException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> getUserNotifications(Long userId, Pageable pageable) {
        Page<NotificationDto> page = notificationRepository
                .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(NotificationService::toDto);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationDto markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));
        if (!notification.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You can only modify your own notifications");
        }
        notification.setRead(true);
        return toDto(notificationRepository.save(notification));
    }

    public static NotificationDto toDto(Notification n) {
        return NotificationDto.builder()
                .id(n.getId())
                .appointmentId(n.getAppointmentId())
                .type(n.getType())
                .title(n.getTitle())
                .message(n.getMessage())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
