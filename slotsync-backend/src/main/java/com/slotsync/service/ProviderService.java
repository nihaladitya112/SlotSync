package com.slotsync.service;

import com.slotsync.dto.PageResponse;
import com.slotsync.dto.ProviderDtos.ProviderProfileRequest;
import com.slotsync.dto.ProviderDtos.ProviderResponse;
import com.slotsync.entity.ProviderProfile;
import com.slotsync.entity.User;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.repository.ProviderProfileRepository;
import com.slotsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProviderService {

    private final ProviderProfileRepository providerProfileRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<ProviderResponse> searchProviders(String specialization, String search, Pageable pageable) {
        String spec = (specialization == null || specialization.isBlank()) ? null : specialization.trim();
        String q = (search == null || search.isBlank()) ? null : search.trim();
        Page<ProviderResponse> page = providerProfileRepository
                .searchActiveProviders(spec, q, pageable)
                .map(ProviderService::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public ProviderResponse getProviderById(Long providerId) {
        ProviderProfile profile = providerProfileRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public ProviderResponse getMyProfile(Long userId) {
        ProviderProfile profile = providerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found for current user"));
        return toResponse(profile);
    }

    @Transactional
    public ProviderResponse upsertMyProfile(Long userId, ProviderProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ProviderProfile profile = providerProfileRepository.findByUserId(userId)
                .orElseGet(() -> ProviderProfile.builder().user(user).active(true).build());

        profile.setSpecialization(request.getSpecialization().trim());
        profile.setQualification(request.getQualification().trim());
        profile.setExperience(request.getExperience());
        profile.setConsultationFee(request.getConsultationFee());
        profile.setDescription(request.getDescription());

        return toResponse(providerProfileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProviderResponse> listAllProviders(Pageable pageable) {
        Page<ProviderResponse> page = providerProfileRepository.findAll(pageable).map(ProviderService::toResponse);
        return PageResponse.from(page);
    }

    @Transactional
    public ProviderResponse setProviderActive(Long providerId, boolean active) {
        ProviderProfile profile = providerProfileRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with id: " + providerId));
        profile.setActive(active);
        return toResponse(providerProfileRepository.save(profile));
    }

    public static ProviderResponse toResponse(ProviderProfile p) {
        return ProviderResponse.builder()
                .id(p.getId())
                .userId(p.getUser().getId())
                .name(p.getUser().getName())
                .email(p.getUser().getEmail())
                .specialization(p.getSpecialization())
                .qualification(p.getQualification())
                .experience(p.getExperience())
                .consultationFee(p.getConsultationFee())
                .description(p.getDescription())
                .active(p.isActive())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
