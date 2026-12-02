package com.placementcopilot.user.service;

import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.service.UserAccountService;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.user.dto.StudentProfileDto;
import com.placementcopilot.user.dto.UpdateStudentProfileRequest;
import com.placementcopilot.user.entity.StudentProfile;
import com.placementcopilot.user.repository.StudentProfileRepository;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class StudentProfileService {

    private final StudentProfileRepository profileRepository;
    private final UserAccountService userAccountService;

    public StudentProfileService(
            StudentProfileRepository profileRepository,
            UserAccountService userAccountService
    ) {
        this.profileRepository = profileRepository;
        this.userAccountService = userAccountService;
    }

    @Transactional
    public StudentProfile createDefaultProfile(
            UUID userId,
            String collegeName,
            String degree,
            Integer graduationYear,
            String targetRole
    ) {
        return profileRepository.findByUserId(userId).orElseGet(() -> {
            StudentProfile profile = new StudentProfile();
            profile.setUserId(userId);
            profile.setCollegeName(trimToNull(collegeName));
            profile.setDegree(trimToNull(degree));
            profile.setGraduationYear(graduationYear);
            profile.setTargetRole(trimToNull(targetRole));
            return profileRepository.save(profile);
        });
    }

    @Transactional(readOnly = true)
    public StudentProfileDto getCurrentProfile(UUID currentUserId) {
        User user = userAccountService.getRequiredUser(currentUserId);
        StudentProfile profile = profileRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));
        return toDto(user, profile);
    }

    @Transactional
    public StudentProfileDto updateCurrentProfile(UUID currentUserId, UpdateStudentProfileRequest request) {
        User user = userAccountService.getRequiredUser(currentUserId);
        if (StringUtils.hasText(request.fullName())) {
            user = userAccountService.updateFullName(currentUserId, request.fullName());
        }

        StudentProfile profile = profileRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));

        if (request.collegeName() != null) {
            profile.setCollegeName(trimToNull(request.collegeName()));
        }
        if (request.degree() != null) {
            profile.setDegree(trimToNull(request.degree()));
        }
        if (request.graduationYear() != null) {
            profile.setGraduationYear(request.graduationYear());
        }
        if (request.targetRole() != null) {
            profile.setTargetRole(trimToNull(request.targetRole()));
        }
        if (StringUtils.hasText(request.experienceLevel())) {
            profile.setExperienceLevel(request.experienceLevel());
        }
        if (request.dailyStudyMinutesTarget() != null) {
            profile.setDailyStudyMinutesTarget(request.dailyStudyMinutesTarget());
        }
        if (StringUtils.hasText(request.timezone())) {
            validateTimezone(request.timezone());
            profile.setTimezone(request.timezone().trim());
        }
        if (request.githubUrl() != null) {
            profile.setGithubUrl(trimToNull(request.githubUrl()));
        }
        if (request.linkedinUrl() != null) {
            profile.setLinkedinUrl(trimToNull(request.linkedinUrl()));
        }
        if (request.bio() != null) {
            profile.setBio(trimToNull(request.bio()));
        }

        StudentProfile saved = profileRepository.save(profile);
        return toDto(user, saved);
    }

    @Transactional
    public StudentProfileDto markOnboardingDetails(
            UUID currentUserId,
            String targetRole,
            Integer dailyStudyMinutesTarget
    ) {
        User user = userAccountService.getRequiredUser(currentUserId);
        StudentProfile profile = profileRepository.findByUserId(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));

        if (targetRole != null) {
            profile.setTargetRole(trimToNull(targetRole));
        }
        if (dailyStudyMinutesTarget != null) {
            profile.setDailyStudyMinutesTarget(dailyStudyMinutesTarget);
        }
        profile.setOnboardingCompleted(true);
        StudentProfile saved = profileRepository.save(profile);
        return toDto(user, saved);
    }

    private void validateTimezone(String tz) {
        try {
            ZoneId.of(tz.trim());
        } catch (Exception ex) {
            throw new BadRequestException("INVALID_TIMEZONE", "Invalid IANA timezone identifier");
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private StudentProfileDto toDto(User user, StudentProfile profile) {
        return new StudentProfileDto(
                profile.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.isEmailVerified(),
                profile.getCollegeName(),
                profile.getDegree(),
                profile.getGraduationYear(),
                profile.getTargetRole(),
                profile.getExperienceLevel(),
                profile.getDailyStudyMinutesTarget(),
                profile.getTimezone(),
                profile.getGithubUrl(),
                profile.getLinkedinUrl(),
                profile.getBio(),
                profile.isOnboardingCompleted(),
                profile.getUpdatedAt()
        );
    }
}
