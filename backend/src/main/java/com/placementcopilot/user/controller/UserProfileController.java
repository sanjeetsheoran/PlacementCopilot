package com.placementcopilot.user.controller;

import com.placementcopilot.common.security.SecurityUtils;
import com.placementcopilot.domain.dto.EnrolledDomainDto;
import com.placementcopilot.domain.dto.UpdateEnrolledDomainsRequest;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.TrackReadinessDto;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.user.dto.OnboardingRequest;
import com.placementcopilot.user.dto.OnboardingResponse;
import com.placementcopilot.user.dto.StudentProfileDto;
import com.placementcopilot.user.dto.UpdateStudentProfileRequest;
import com.placementcopilot.user.service.StudentProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "User Profile", description = "Authenticated user profile and onboarding endpoints")
public class UserProfileController {

    private final StudentProfileService studentProfileService;
    private final DomainEnrollmentService domainEnrollmentService;
    private final ProgressService progressService;

    public UserProfileController(
            StudentProfileService studentProfileService,
            DomainEnrollmentService domainEnrollmentService,
            ProgressService progressService
    ) {
        this.studentProfileService = studentProfileService;
        this.domainEnrollmentService = domainEnrollmentService;
        this.progressService = progressService;
    }

    @GetMapping("/profile")
    @Operation(summary = "Retrieve current authenticated user's profile")
    public ResponseEntity<StudentProfileDto> getMyProfile() {
        return ResponseEntity.ok(studentProfileService.getCurrentProfile(SecurityUtils.getCurrentUserId()));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update current authenticated user's profile")
    public ResponseEntity<StudentProfileDto> updateMyProfile(
            @Valid @RequestBody UpdateStudentProfileRequest request
    ) {
        return ResponseEntity.ok(
                studentProfileService.updateCurrentProfile(SecurityUtils.getCurrentUserId(), request)
        );
    }

    @PatchMapping("/onboarding")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Complete student domain selection onboarding")
    public ResponseEntity<OnboardingResponse> completeOnboarding(
            @Valid @RequestBody OnboardingRequest request
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        List<UpdateEnrolledDomainsRequest.DomainSelectionItem> items = request.selectedDomainIds().stream()
                .map(id -> new UpdateEnrolledDomainsRequest.DomainSelectionItem(id, null))
                .toList();
        List<EnrolledDomainDto> enrolled = domainEnrollmentService.replaceMyDomains(
                userId,
                new UpdateEnrolledDomainsRequest(items)
        );
        progressService.evictReadinessCache(userId);
        ReadinessSummaryDto summary = progressService.getReadinessSummary(userId);
        Map<UUID, BigDecimal> readinessMap = summary.tracks().stream()
                .collect(Collectors.toMap(TrackReadinessDto::domainId, TrackReadinessDto::readinessPercent));
        List<EnrolledDomainDto> enriched = enrolled.stream()
                .map(d -> new EnrolledDomainDto(
                        d.domainId(),
                        d.slug(),
                        d.name(),
                        d.description(),
                        d.mandatory(),
                        d.priorityWeight(),
                        readinessMap.getOrDefault(d.domainId(), BigDecimal.ZERO),
                        d.enrolledAt()
                ))
                .toList();
        StudentProfileDto profile = studentProfileService.markOnboardingDetails(
                userId,
                request.targetRole(),
                request.dailyStudyMinutesTarget()
        );
        return ResponseEntity.ok(new OnboardingResponse(profile, enriched));
    }
}
