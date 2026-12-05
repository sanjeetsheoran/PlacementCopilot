package com.placementcopilot.phase8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.placementcopilot.admin.dto.PlatformAnalyticsDto;
import com.placementcopilot.admin.dto.UpdateStudentStatusRequest;
import com.placementcopilot.admin.service.AdminPlatformService;
import com.placementcopilot.admin.service.AuditLogService;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.repository.AiConfigRepository;
import com.placementcopilot.ai.repository.AiUsageLogRepository;
import com.placementcopilot.application.repository.JobApplicationRepository;
import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.repository.RefreshTokenRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.domain.repository.DomainRepository;
import com.placementcopilot.domain.repository.SubtopicRepository;
import com.placementcopilot.domain.repository.SyllabusVersionRepository;
import com.placementcopilot.domain.repository.TopicRepository;
import com.placementcopilot.domain.repository.UserDomainRepository;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.service.ProductivityService;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.resume.repository.ResumeAnalysisRepository;
import com.placementcopilot.resume.repository.ResumeRepository;
import com.placementcopilot.user.repository.StudentProfileRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdminPlatformUnitTest {

    private AdminPlatformService createService(
            UserRepository userRepo,
            UserRoleRepository userRoleRepo,
            RefreshTokenRepository refreshRepo,
            StudentProfileRepository profileRepo,
            DomainRepository domainRepo,
            TopicRepository topicRepo,
            SubtopicRepository subtopicRepo,
            SyllabusVersionRepository versionRepo,
            UserDomainRepository userDomainRepo,
            ProgressService progressService,
            ProductivityService productivityService,
            ResumeRepository resumeRepo,
            ResumeAnalysisRepository analysisRepo,
            JobApplicationRepository appRepo,
            AiConfigRepository aiConfigRepo,
            AiUsageLogRepository aiUsageRepo,
            AuditLogService auditLogService
    ) {
        return new AdminPlatformService(
                userRepo,
                userRoleRepo,
                refreshRepo,
                profileRepo,
                domainRepo,
                topicRepo,
                subtopicRepo,
                versionRepo,
                userDomainRepo,
                progressService,
                productivityService,
                resumeRepo,
                analysisRepo,
                appRepo,
                aiConfigRepo,
                aiUsageRepo,
                auditLogService
        );
    }

    @Test
    void preventsAdminSelfDeactivationWith400Error() {
        UUID adminId = UUID.randomUUID();
        UserRepository userRepo = mock(UserRepository.class);
        AuditLogService auditService = mock(AuditLogService.class);

        AdminPlatformService service = createService(
                userRepo,
                mock(UserRoleRepository.class),
                mock(RefreshTokenRepository.class),
                mock(StudentProfileRepository.class),
                mock(DomainRepository.class),
                mock(TopicRepository.class),
                mock(SubtopicRepository.class),
                mock(SyllabusVersionRepository.class),
                mock(UserDomainRepository.class),
                mock(ProgressService.class),
                mock(ProductivityService.class),
                mock(ResumeRepository.class),
                mock(ResumeAnalysisRepository.class),
                mock(JobApplicationRepository.class),
                mock(AiConfigRepository.class),
                mock(AiUsageLogRepository.class),
                auditService
        );

        assertThatThrownBy(() -> service.updateStudentStatus(
                adminId,
                adminId,
                new UpdateStudentStatusRequest(false, "Self lock test"),
                "127.0.0.1"
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("deactivate their own account");

        verifyNoInteractions(userRepo, auditService);
    }

    @Test
    void rejectsNonStudentTargetAccountOnStatusUpdate() {
        UUID adminId = UUID.randomUUID();
        UUID otherAdminId = UUID.randomUUID();
        UserRepository userRepo = mock(UserRepository.class);
        UserRoleRepository roleRepo = mock(UserRoleRepository.class);

        User other = new User();
        other.setId(otherAdminId);
        other.setEmail("other.admin@example.com");
        other.setFullName("Other Admin");
        when(userRepo.findById(otherAdminId)).thenReturn(Optional.of(other));
        when(roleRepo.existsByUserIdAndRoleName(otherAdminId, Role.ROLE_STUDENT)).thenReturn(false);

        AdminPlatformService service = createService(
                userRepo,
                roleRepo,
                mock(RefreshTokenRepository.class),
                mock(StudentProfileRepository.class),
                mock(DomainRepository.class),
                mock(TopicRepository.class),
                mock(SubtopicRepository.class),
                mock(SyllabusVersionRepository.class),
                mock(UserDomainRepository.class),
                mock(ProgressService.class),
                mock(ProductivityService.class),
                mock(ResumeRepository.class),
                mock(ResumeAnalysisRepository.class),
                mock(JobApplicationRepository.class),
                mock(AiConfigRepository.class),
                mock(AiUsageLogRepository.class),
                mock(AuditLogService.class)
        );

        assertThatThrownBy(() -> service.updateStudentStatus(
                adminId,
                otherAdminId,
                new UpdateStudentStatusRequest(false, "Invalid target"),
                "127.0.0.1"
        ))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not a student");
    }

    @Test
    void platformAnalyticsComputesAiErrorRateAndAggregatesCleanly() {
        UUID s1 = UUID.randomUUID();
        User student = new User();
        student.setId(s1);
        student.setActive(true);
        student.setEmailVerified(true);

        UserRoleRepository roleRepo = mock(UserRoleRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ProductivityService prodService = mock(ProductivityService.class);
        AiUsageLogRepository aiUsageRepo = mock(AiUsageLogRepository.class);
        AiConfigRepository aiConfigRepo = mock(AiConfigRepository.class);

        when(roleRepo.findUserIdsByRoleName(Role.ROLE_STUDENT)).thenReturn(List.of(s1));
        when(userRepo.findAllById(java.util.Set.of(s1))).thenReturn(List.of(student));
        when(prodService.getStreakSummary(s1)).thenReturn(
                new StreakSummaryDto(3, 5, true, 60, 2, LocalDate.of(2026, 12, 2), "Asia/Kolkata")
        );

        AiConfig cfg = new AiConfig();
        cfg.setFeatureKey("STUDY_ASSISTANT");
        when(aiConfigRepo.findAllByOrderByFeatureKeyAsc()).thenReturn(List.of(cfg));

        AiUsageLog okLog = new AiUsageLog();
        okLog.setFeatureKey("STUDY_ASSISTANT");
        okLog.setStatus(AiUsageLog.STATUS_SUCCESS);
        okLog.setTotalTokens(400);

        AiUsageLog errLog = new AiUsageLog();
        errLog.setFeatureKey("STUDY_ASSISTANT");
        errLog.setStatus(AiUsageLog.STATUS_FAILED);
        errLog.setTotalTokens(0);

        when(aiUsageRepo.findAll()).thenReturn(List.of(okLog, errLog));

        AdminPlatformService service = createService(
                userRepo,
                roleRepo,
                mock(RefreshTokenRepository.class),
                mock(StudentProfileRepository.class),
                mock(DomainRepository.class),
                mock(TopicRepository.class),
                mock(SubtopicRepository.class),
                mock(SyllabusVersionRepository.class),
                mock(UserDomainRepository.class),
                mock(ProgressService.class),
                prodService,
                mock(ResumeRepository.class),
                mock(ResumeAnalysisRepository.class),
                mock(JobApplicationRepository.class),
                aiConfigRepo,
                aiUsageRepo,
                mock(AuditLogService.class)
        );

        PlatformAnalyticsDto stats = service.getPlatformAnalytics();
        assertThat(stats.totalStudents()).isEqualTo(1);
        assertThat(stats.studentsWithActiveStreak()).isEqualTo(1);
        assertThat(stats.totalAiRequests()).isEqualTo(2);
        assertThat(stats.failedOrLimitedAiRequests()).isEqualTo(1);
        assertThat(stats.aiErrorRatePercent()).isEqualTo(50.0);
        assertThat(stats.totalAiTokens()).isEqualTo(400);
    }
}
