package com.slotsync.service;

import com.slotsync.dto.AuthDtos.*;
import com.slotsync.entity.ProviderProfile;
import com.slotsync.entity.Role;
import com.slotsync.entity.User;
import com.slotsync.exception.BadRequestException;
import com.slotsync.exception.ConflictException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.repository.ProviderProfileRepository;
import com.slotsync.repository.UserRepository;
import com.slotsync.security.CustomUserDetails;
import com.slotsync.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }

        Role requestedRole = request.getRole() == null ? Role.USER : request.getRole();
        if (requestedRole == Role.ADMIN) {
            throw new BadRequestException("ADMIN accounts cannot be created via public registration");
        }

        User user = User.builder()
                .name(request.getName().trim())
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(requestedRole)
                .enabled(true)
                .build();
        User saved = userRepository.save(user);

        Long providerProfileId = null;
        if (requestedRole == Role.SERVICE_PROVIDER) {
            ProviderProfile profile = ProviderProfile.builder()
                    .user(saved)
                    .specialization(blankToDefault(request.getSpecialization(), "General Medicine"))
                    .qualification(blankToDefault(request.getQualification(), "MBBS"))
                    .experience(request.getExperience() != null ? Math.max(0, request.getExperience()) : 0)
                    .consultationFee(request.getConsultationFee() != null ? request.getConsultationFee() : new BigDecimal("500.00"))
                    .description(request.getDescription())
                    .active(true)
                    .build();
            providerProfileId = providerProfileRepository.save(profile).getId();
        }

        CustomUserDetails details = new CustomUserDetails(saved);
        String token = jwtService.generateToken(details);
        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(saved, providerProfileId))
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword())
        );

        CustomUserDetails details = (CustomUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(details.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Long providerProfileId = providerProfileRepository.findByUserId(user.getId())
                .map(ProviderProfile::getId)
                .orElse(null);

        String token = jwtService.generateToken(details);
        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(user, providerProfileId))
                .build();
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Long providerProfileId = providerProfileRepository.findByUserId(user.getId())
                .map(ProviderProfile::getId)
                .orElse(null);
        return toUserResponse(user, providerProfileId);
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setName(request.getName().trim());
        User saved = userRepository.save(user);
        Long providerProfileId = providerProfileRepository.findByUserId(saved.getId())
                .map(ProviderProfile::getId)
                .orElse(null);
        return toUserResponse(saved, providerProfileId);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BadRequestException("New password must be different from your current password");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    public static UserResponse toUserResponse(User user, Long providerProfileId) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .enabled(user.isEnabled())
                .createdAt(user.getCreatedAt())
                .providerProfileId(providerProfileId)
                .build();
    }

    private String blankToDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
