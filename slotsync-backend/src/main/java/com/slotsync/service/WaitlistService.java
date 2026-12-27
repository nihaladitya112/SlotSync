package com.slotsync.service;

import com.slotsync.dto.WaitlistDtos.WaitlistResponse;
import com.slotsync.entity.ProviderProfile;
import com.slotsync.entity.User;
import com.slotsync.entity.WaitlistEntry;
import com.slotsync.entity.WaitlistStatus;
import com.slotsync.exception.ConflictException;
import com.slotsync.exception.ForbiddenException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.repository.ProviderProfileRepository;
import com.slotsync.repository.UserRepository;
import com.slotsync.repository.WaitlistEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WaitlistService {

    private final WaitlistEntryRepository waitlistEntryRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final UserRepository userRepository;

    @Transactional
    public WaitlistResponse joinWaitlist(Long patientId, Long providerId) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        ProviderProfile provider = providerProfileRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));

        if (!provider.isActive()) {
            throw new ConflictException("This provider is currently inactive");
        }
        if (provider.getUser().getId().equals(patientId)) {
            throw new ForbiddenException("A provider cannot join their own waitlist");
        }
        if (waitlistEntryRepository.existsByPatientIdAndProviderIdAndStatus(patientId, providerId, WaitlistStatus.WAITING)) {
            throw new ConflictException("You are already on the waitlist for this provider");
        }

        WaitlistEntry saved = waitlistEntryRepository.save(WaitlistEntry.builder()
                .patient(patient)
                .provider(provider)
                .status(WaitlistStatus.WAITING)
                .build());
        return toResponse(saved);
    }

    @Transactional
    public void leaveWaitlist(Long entryId, Long patientId) {
        WaitlistEntry entry = waitlistEntryRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Waitlist entry not found"));
        if (!entry.getPatient().getId().equals(patientId)) {
            throw new ForbiddenException("You can only remove your own waitlist entries");
        }
        entry.setStatus(WaitlistStatus.LEFT);
        waitlistEntryRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<WaitlistResponse> getMyWaitlist(Long patientId) {
        return waitlistEntryRepository
                .findByPatientIdAndStatusInOrderByCreatedAtDesc(
                        patientId,
                        List.of(WaitlistStatus.WAITING, WaitlistStatus.NOTIFIED)
                )
                .stream()
                .map(WaitlistService::toResponse)
                .toList();
    }

    public static WaitlistResponse toResponse(WaitlistEntry w) {
        return WaitlistResponse.builder()
                .id(w.getId())
                .providerId(w.getProvider().getId())
                .providerName(w.getProvider().getUser().getName())
                .specialization(w.getProvider().getSpecialization())
                .status(w.getStatus())
                .notifiedAt(w.getNotifiedAt())
                .createdAt(w.getCreatedAt())
                .build();
    }
}
