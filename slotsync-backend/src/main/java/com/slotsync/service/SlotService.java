package com.slotsync.service;

import com.slotsync.dto.SlotDtos.BulkSlotRequest;
import com.slotsync.dto.SlotDtos.BulkSlotResponse;
import com.slotsync.dto.SlotDtos.CreateSlotRequest;
import com.slotsync.dto.SlotDtos.SlotResponse;
import com.slotsync.dto.SlotDtos.UpdateSlotRequest;
import com.slotsync.entity.AppointmentSlot;
import com.slotsync.entity.ProviderProfile;
import com.slotsync.entity.SlotStatus;
import com.slotsync.exception.BadRequestException;
import com.slotsync.exception.ConflictException;
import com.slotsync.exception.ForbiddenException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.realtime.RealtimeEventService;
import com.slotsync.repository.AppointmentSlotRepository;
import com.slotsync.repository.ProviderProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SlotService {

    private final AppointmentSlotRepository slotRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final RealtimeEventService realtimeEventService;

    @Transactional
    public SlotResponse createSlot(Long providerUserId, CreateSlotRequest request) {
        ProviderProfile provider = providerProfileRepository.findByUserId(providerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found. Please complete your profile first."));

        validateSlotTimes(request.getStartTime(), request.getEndTime());

        if (slotRepository.existsOverlappingSlot(provider.getId(), request.getStartTime(), request.getEndTime(), SlotStatus.BLOCKED)) {
            throw new ConflictException("This time slot overlaps with an existing slot");
        }

        AppointmentSlot slot = AppointmentSlot.builder()
                .provider(provider)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .status(SlotStatus.AVAILABLE)
                .build();

        SlotResponse response = toResponse(slotRepository.save(slot));
        realtimeEventService.sendSlotUpdateAfterCommit(provider.getId(), response);
        return response;
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlotsForProvider(Long providerId) {
        if (!providerProfileRepository.existsById(providerId)) {
            throw new ResourceNotFoundException("Provider not found with id: " + providerId);
        }
        return slotRepository
                .findByProviderIdAndStatusAndStartTimeAfterOrderByStartTimeAsc(
                        providerId, SlotStatus.AVAILABLE, LocalDateTime.now()
                )
                .stream()
                .map(SlotService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getMySlots(Long providerUserId) {
        ProviderProfile provider = providerProfileRepository.findByUserId(providerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found"));
        return slotRepository.findByProviderIdOrderByStartTimeAsc(provider.getId())
                .stream()
                .map(SlotService::toResponse)
                .toList();
    }

    @Transactional
    public SlotResponse updateSlot(Long providerUserId, Long slotId, UpdateSlotRequest request) {
        AppointmentSlot slot = slotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found with id: " + slotId));

        if (!slot.getProvider().getUser().getId().equals(providerUserId)) {
            throw new ForbiddenException("You can only manage your own appointment slots");
        }

        if (slot.getStatus() == SlotStatus.BOOKED) {
            throw new ConflictException("Cannot modify or block a slot that is currently BOOKED");
        }

        LocalDateTime newStart = request.getStartTime() != null ? request.getStartTime() : slot.getStartTime();
        LocalDateTime newEnd = request.getEndTime() != null ? request.getEndTime() : slot.getEndTime();

        if (request.getStartTime() != null || request.getEndTime() != null) {
            validateSlotTimes(newStart, newEnd);
            if (slotRepository.existsOverlappingSlotExcludingId(
                    slot.getProvider().getId(), slot.getId(), newStart, newEnd, SlotStatus.BLOCKED)) {
                throw new ConflictException("Updated time slot overlaps with another slot");
            }
            slot.setStartTime(newStart);
            slot.setEndTime(newEnd);
        }

        if (request.getStatus() != null) {
            if (request.getStatus() == SlotStatus.BOOKED) {
                throw new BadRequestException("Slots can only be marked BOOKED through the appointment booking endpoint");
            }
            slot.setStatus(request.getStatus());
        }

        SlotResponse response = toResponse(slotRepository.save(slot));
        realtimeEventService.sendSlotUpdateAfterCommit(slot.getProvider().getId(), response);
        return response;
    }

    @Transactional
    public BulkSlotResponse generateBulkSlots(Long providerUserId, BulkSlotRequest request) {
        ProviderProfile provider = providerProfileRepository.findByUserId(providerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found. Please complete your profile first."));

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("End date must be on or after start date");
        }
        long daySpan = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) + 1;
        if (daySpan > 31) {
            throw new BadRequestException("Bulk generation is limited to 31 days at a time");
        }
        if (!request.getDailyEndTime().isAfter(request.getDailyStartTime())) {
            throw new BadRequestException("Daily end time must be after daily start time");
        }

        boolean hasBreak = request.getBreakStartTime() != null && request.getBreakEndTime() != null;
        if (hasBreak && !request.getBreakEndTime().isAfter(request.getBreakStartTime())) {
            throw new BadRequestException("Break end time must be after break start time");
        }

        Set<DayOfWeek> allowedDays = (request.getDaysOfWeek() == null || request.getDaysOfWeek().isEmpty())
                ? Set.of(DayOfWeek.values())
                : request.getDaysOfWeek();

        LocalDateTime now = LocalDateTime.now();
        int duration = request.getSlotDurationMinutes();
        int skipped = 0;
        List<SlotResponse> created = new ArrayList<>();

        for (LocalDate day = request.getStartDate(); !day.isAfter(request.getEndDate()); day = day.plusDays(1)) {
            if (!allowedDays.contains(day.getDayOfWeek())) {
                continue;
            }
            LocalTime cursor = request.getDailyStartTime();
            while (!cursor.plusMinutes(duration).isAfter(request.getDailyEndTime())) {
                if (created.size() >= 200) {
                    throw new BadRequestException("Bulk generation capped at 200 slots per request; narrow your date range or increase duration");
                }
                LocalTime slotEndTime = cursor.plusMinutes(duration);

                boolean overlapsBreak = hasBreak
                        && cursor.isBefore(request.getBreakEndTime())
                        && slotEndTime.isAfter(request.getBreakStartTime());

                LocalDateTime startDt = LocalDateTime.of(day, cursor);
                LocalDateTime endDt = LocalDateTime.of(day, slotEndTime);

                if (overlapsBreak || startDt.isBefore(now)) {
                    skipped++;
                } else if (slotRepository.existsOverlappingSlot(provider.getId(), startDt, endDt, SlotStatus.BLOCKED)) {
                    skipped++;
                } else {
                    AppointmentSlot slot = AppointmentSlot.builder()
                            .provider(provider)
                            .startTime(startDt)
                            .endTime(endDt)
                            .status(SlotStatus.AVAILABLE)
                            .build();
                    SlotResponse resp = toResponse(slotRepository.save(slot));
                    created.add(resp);
                    realtimeEventService.sendSlotUpdateAfterCommit(provider.getId(), resp);
                }
                cursor = slotEndTime;
            }
        }

        return BulkSlotResponse.builder()
                .createdCount(created.size())
                .skippedCount(skipped)
                .createdSlots(created)
                .build();
    }

    private void validateSlotTimes(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new BadRequestException("Start time and end time are required");
        }
        if (!end.isAfter(start)) {
            throw new BadRequestException("End time must be after start time");
        }
        if (start.isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Cannot create or schedule a slot in the past");
        }
    }

    public static SlotResponse toResponse(AppointmentSlot s) {
        return SlotResponse.builder()
                .id(s.getId())
                .providerId(s.getProvider().getId())
                .providerName(s.getProvider().getUser().getName())
                .specialization(s.getProvider().getSpecialization())
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .status(s.getStatus())
                .createdAt(s.getCreatedAt())
                .build();
    }
}
