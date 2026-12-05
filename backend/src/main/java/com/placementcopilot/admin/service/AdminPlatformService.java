package com.placementcopilot.admin.service;

import com.placementcopilot.admin.dto.AdminStudentDetailDto;
import com.placementcopilot.admin.dto.AdminStudentSummaryDto;
import com.placementcopilot.admin.dto.PlatformAnalyticsDto;
import com.placementcopilot.admin.dto.UpdateStudentStatusRequest;
import com.placementcopilot.ai.dto.AiConfigDto;
import com.placementcopilot.ai.dto.UpdateAiConfigRequest;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.entity.AiUsageLog;
import com.placementcopilot.ai.repository.AiConfigRepository;
import com.placementcopilot.ai.repository.AiUsageLogRepository;
import com.placementcopilot.application.entity.JobApplication;
import com.placementcopilot.application.repository.JobApplicationRepository;
import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.repository.RefreshTokenRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.SyllabusVersion;
import com.placementcopilot.domain.entity.UserDomain;
import com.placementcopilot.domain.repository.DomainRepository;
import com.placementcopilot.domain.repository.SubtopicRepository;
import com.placementcopilot.domain.repository.SyllabusVersionRepository;
import com.placementcopilot.domain.repository.TopicRepository;
import com.placementcopilot.domain.repository.UserDomainRepository;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.dto.WeeklySummaryDto;
import com.placementcopilot.productivity.service.ProductivityService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.resume.entity.ResumeAnalysis;
import com.placementcopilot.resume.repository.ResumeAnalysisRepository;
import com.placementcopilot.resume.repository.ResumeRepository;
import com.placementcopilot.user.entity.StudentProfile;
import com.placementcopilot.user.repository.StudentProfileRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminPlatformService {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final StudentProfileRepository profileRepository;
    private final DomainRepository domainRepository;
    private final TopicRepository topicRepository;
    private final SubtopicRepository subtopicRepository;
    private final SyllabusVersionRepository syllabusVersionRepository;
    private final UserDomainRepository userDomainRepository;
    private final ProgressService progressService;
    private final ProductivityService productivityService;
    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final AiConfigRepository aiConfigRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final AuditLogService auditLogService;

    public AdminPlatformService(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            RefreshTokenRepository refreshTokenRepository,
            StudentProfileRepository profileRepository,
            DomainRepository domainRepository,
            TopicRepository topicRepository,
            SubtopicRepository subtopicRepository,
            SyllabusVersionRepository syllabusVersionRepository,
            UserDomainRepository userDomainRepository,
            ProgressService progressService,
            ProductivityService productivityService,
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            JobApplicationRepository jobApplicationRepository,
            AiConfigRepository aiConfigRepository,
            AiUsageLogRepository aiUsageLogRepository,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.profileRepository = profileRepository;
        this.domainRepository = domainRepository;
        this.topicRepository = topicRepository;
        this.subtopicRepository = subtopicRepository;
        this.syllabusVersionRepository = syllabusVersionRepository;
        this.userDomainRepository = userDomainRepository;
        this.progressService = progressService;
        this.productivityService = productivityService;
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.aiConfigRepository = aiConfigRepository;
        this.aiUsageLogRepository = aiUsageLogRepository;
        this.auditLogService = auditLogService;
    }

    // ==================== Student Management ====================

    @Transactional
    public PageResponse<AdminStudentSummaryDto> listStudents(
            String search,
            Boolean active,
            int page,
            int size
    ) {
        Set<UUID> studentIds = Set.copyOf(userRoleRepository.findUserIdsByRoleName(Role.ROLE_STUDENT));
        List<User> allStudents = studentIds.isEmpty()
                ? List.of()
                : userRepository.findAllById(studentIds).stream()
                        .filter(u -> matchesFilter(u, search, active))
                        .sorted(Comparator.comparing(User::getCreatedAt).reversed())
                        .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        int fromIndex = Math.min(safePage * safeSize, allStudents.size());
        int toIndex = Math.min(fromIndex + safeSize, allStudents.size());
        List<User> slice = allStudents.subList(fromIndex, toIndex);

        Map<UUID, Long> appsCountByUser = jobApplicationRepository.findAll().stream()
                .collect(Collectors.groupingBy(JobApplication::getUserId, Collectors.counting()));
        Map<UUID, StudentProfile> profilesByUser = profileRepository.findAll().stream()
                .collect(Collectors.toMap(StudentProfile::getUserId, Function.identity(), (a, b) -> a));

        List<AdminStudentSummaryDto> content = new ArrayList<>(slice.size());
        for (User user : slice) {
            content.add(buildStudentSummary(
                    user,
                    profilesByUser.get(user.getId()),
                    appsCountByUser.getOrDefault(user.getId(), 0L)
            ));
        }

        PageImpl<AdminStudentSummaryDto> pageResult = new PageImpl<>(
                content,
                PageRequest.of(safePage, safeSize),
                allStudents.size()
        );
        return PageResponse.from(pageResult);
    }

    @Transactional
    public AdminStudentDetailDto getStudentDetail(UUID userId) {
        User user = findStudentOrThrow(userId);
        StudentProfile profile = profileRepository.findByUserId(userId).orElse(null);
        ReadinessSummaryDto readiness = progressService.getReadinessSummary(userId);
        StreakSummaryDto streak = productivityService.getStreakSummary(userId);
        WeeklySummaryDto weekly = productivityService.getWeeklySummary(userId);
        long totalResumes = resumeRepository.countByUserId(userId);

        Map<String, Long> funnel = initFunnelMap();
        for (JobApplication app : jobApplicationRepository.findAllByUserIdWithRelations(userId)) {
            funnel.merge(app.getStage(), 1L, Long::sum);
        }

        return new AdminStudentDetailDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.isActive(),
                user.isEmailVerified(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                profile != null ? profile.getCollegeName() : null,
                profile != null ? profile.getDegree() : null,
                profile != null ? profile.getGraduationYear() : null,
                profile != null ? profile.getTargetRole() : null,
                profile != null ? profile.getExperienceLevel() : "FRESHER",
                profile != null ? profile.getDailyStudyMinutesTarget() : 120,
                profile != null ? profile.getTimezone() : "Asia/Kolkata",
                readiness.overallReadinessPercent(),
                readiness.tracks(),
                streak.currentStreak(),
                streak.longestStreak(),
                weekly.totalMinutes(),
                totalResumes,
                funnel
        );
    }

    @Transactional
    public AdminStudentSummaryDto updateStudentStatus(
            UUID adminUserId,
            UUID targetUserId,
            UpdateStudentStatusRequest req,
            String ipAddress
    ) {
        if (adminUserId.equals(targetUserId) && !req.active()) {
            throw new BadRequestException("SELF_DEACTIVATION_FORBIDDEN", "Administrators cannot deactivate their own account");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + targetUserId));
        if (!userRoleRepository.existsByUserIdAndRoleName(targetUserId, Role.ROLE_STUDENT)) {
            throw new BadRequestException("NOT_A_STUDENT", "Target user is not a student account");
        }

        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("userId", user.getId());
        beforeState.put("email", user.getEmail());
        beforeState.put("active", user.isActive());

        user.setActive(req.active());
        user = userRepository.save(user);

        if (!user.isActive()) {
            refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        }

        Map<String, Object> afterState = new LinkedHashMap<>();
        afterState.put("userId", user.getId());
        afterState.put("email", user.getEmail());
        afterState.put("active", user.isActive());
        afterState.put("reason", req.reason().trim());

        auditLogService.record(
                user.isActive() ? "ACTIVATE_STUDENT" : "DEACTIVATE_STUDENT",
                "USER",
                user.getId(),
                beforeState,
                afterState,
                ipAddress
        );

        StudentProfile profile = profileRepository.findByUserId(user.getId()).orElse(null);
        long appCount = jobApplicationRepository.findAllByUserIdWithRelations(user.getId()).size();
        return buildStudentSummary(user, profile, appCount);
    }

    // ==================== AI Config Management ====================

    @Transactional(readOnly = true)
    public List<AiConfigDto> listAiConfigs() {
        return aiConfigRepository.findAllByOrderByFeatureKeyAsc().stream()
                .map(this::toAiConfigDto)
                .toList();
    }

    @Transactional
    public AiConfigDto updateAiConfig(
            String featureKey,
            UpdateAiConfigRequest req,
            UUID adminUserId,
            String ipAddress
    ) {
        String normalizedKey = featureKey.trim().toUpperCase(Locale.ROOT);
        AiConfig config = aiConfigRepository.findByFeatureKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("AI configuration not found: " + normalizedKey));

        AiConfigDto before = toAiConfigDto(config);

        config.setModelName(req.modelName().trim());
        config.setFallbackModelName(StringUtils.hasText(req.fallbackModelName()) ? req.fallbackModelName().trim() : null);
        config.setTemperature(req.temperature());
        config.setMaxOutputTokens(req.maxOutputTokens());
        config.setDailyUserLimit(req.dailyUserLimit());
        config.setSystemPromptOverride(StringUtils.hasText(req.systemPromptOverride()) ? req.systemPromptOverride().trim() : null);
        config.setEnabled(req.enabled());
        config.setUpdatedBy(adminUserId);
        config = aiConfigRepository.saveAndFlush(config);

        AiConfigDto after = toAiConfigDto(config);
        auditLogService.record("UPDATE_AI_CONFIG", "AI_CONFIG", config.getId(), before, after, ipAddress);
        return after;
    }

    // ==================== Platform Analytics ====================

    @Transactional(readOnly = true)
    public PlatformAnalyticsDto getPlatformAnalytics() {
        List<UUID> studentIdList = userRoleRepository.findUserIdsByRoleName(Role.ROLE_STUDENT);
        Set<UUID> studentIds = Set.copyOf(studentIdList);
        List<User> students = studentIds.isEmpty() ? List.of() : userRepository.findAllById(studentIds);

        long totalStudents = students.size();
        long activeStudents = students.stream().filter(User::isActive).count();
        long verifiedStudents = students.stream().filter(User::isEmailVerified).count();

        long studentsWithActiveStreak = 0;
        for (User s : students) {
            if (productivityService.getStreakSummary(s.getId()).currentStreak() > 0) {
                studentsWithActiveStreak++;
            }
        }

        List<Domain> domains = domainRepository.findAllByOrderByDisplayOrderAscNameAsc();
        long totalDomains = domains.size();
        long totalTopics = topicRepository.count();
        long totalSubtopics = subtopicRepository.count();
        long publishedVersions = syllabusVersionRepository.findAll().stream()
                .filter(v -> SyllabusVersion.STATUS_PUBLISHED.equals(v.getStatus()))
                .count();

        Map<UUID, Long> domainCounts = new HashMap<>();
        for (UserDomain ud : userDomainRepository.findAll()) {
            if (studentIds.contains(ud.getUserId())) {
                domainCounts.merge(ud.getDomain().getId(), 1L, Long::sum);
            }
        }
        List<PlatformAnalyticsDto.DomainEnrollmentStatDto> domainStats = domains.stream()
                .map(d -> new PlatformAnalyticsDto.DomainEnrollmentStatDto(
                        d.getId(),
                        d.getName(),
                        d.isMandatory(),
                        domainCounts.getOrDefault(d.getId(), 0L)
                ))
                .toList();

        long totalResumes = resumeRepository.count();
        List<ResumeAnalysis> analyses = resumeAnalysisRepository.findAll();
        Double averageAtsScore = analyses.isEmpty()
                ? null
                : analyses.stream().mapToInt(ResumeAnalysis::getOverallScore).average().orElse(0.0);

        List<JobApplication> allApps = jobApplicationRepository.findAll();
        long totalApplications = allApps.size();
        Map<String, Long> funnel = initFunnelMap();
        for (JobApplication app : allApps) {
            funnel.merge(app.getStage(), 1L, Long::sum);
        }

        List<AiUsageLog> usageLogs = aiUsageLogRepository.findAll();
        long totalAiRequests = usageLogs.size();
        long failedOrLimited = usageLogs.stream()
                .filter(u -> !AiUsageLog.STATUS_SUCCESS.equals(u.getStatus()))
                .count();
        double aiErrorRatePercent = totalAiRequests == 0
                ? 0.0
                : Math.round((failedOrLimited * 10000.0) / totalAiRequests) / 100.0;
        long totalAiTokens = usageLogs.stream().mapToLong(AiUsageLog::getTotalTokens).sum();

        Map<String, List<AiUsageLog>> logsByFeature = usageLogs.stream()
                .collect(Collectors.groupingBy(AiUsageLog::getFeatureKey));
        List<PlatformAnalyticsDto.AiFeatureUsageStatDto> aiStats = aiConfigRepository.findAllByOrderByFeatureKeyAsc().stream()
                .map(cfg -> {
                    List<AiUsageLog> logs = logsByFeature.getOrDefault(cfg.getFeatureKey(), List.of());
                    long successCount = logs.stream().filter(l -> AiUsageLog.STATUS_SUCCESS.equals(l.getStatus())).count();
                    long errCount = logs.size() - successCount;
                    long tokens = logs.stream().mapToLong(AiUsageLog::getTotalTokens).sum();
                    return new PlatformAnalyticsDto.AiFeatureUsageStatDto(
                            cfg.getFeatureKey(),
                            logs.size(),
                            successCount,
                            errCount,
                            tokens
                    );
                })
                .toList();

        return new PlatformAnalyticsDto(
                totalStudents,
                activeStudents,
                verifiedStudents,
                studentsWithActiveStreak,
                totalDomains,
                totalTopics,
                totalSubtopics,
                publishedVersions,
                totalResumes,
                averageAtsScore != null ? Math.round(averageAtsScore * 10.0) / 10.0 : null,
                totalApplications,
                funnel,
                totalAiRequests,
                failedOrLimited,
                aiErrorRatePercent,
                totalAiTokens,
                domainStats,
                aiStats
        );
    }

    // ==================== Helpers ====================

    private User findStudentOrThrow(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + userId));
        if (!userRoleRepository.existsByUserIdAndRoleName(userId, Role.ROLE_STUDENT)) {
            throw new ResourceNotFoundException("Student not found: " + userId);
        }
        return user;
    }

    private boolean matchesFilter(User u, String search, Boolean active) {
        if (active != null && u.isActive() != active) {
            return false;
        }
        if (StringUtils.hasText(search)) {
            String needle = search.trim().toLowerCase(Locale.ROOT);
            boolean nameMatch = u.getFullName() != null && u.getFullName().toLowerCase(Locale.ROOT).contains(needle);
            boolean emailMatch = u.getEmail() != null && u.getEmail().toLowerCase(Locale.ROOT).contains(needle);
            return nameMatch || emailMatch;
        }
        return true;
    }

    private AdminStudentSummaryDto buildStudentSummary(User user, StudentProfile profile, long appsCount) {
        ReadinessSummaryDto readiness = progressService.getReadinessSummary(user.getId());
        StreakSummaryDto streak = productivityService.getStreakSummary(user.getId());
        return new AdminStudentSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.isActive(),
                user.isEmailVerified(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                profile != null ? profile.getCollegeName() : null,
                profile != null ? profile.getTargetRole() : null,
                profile != null ? profile.getExperienceLevel() : "FRESHER",
                readiness.overallReadinessPercent(),
                streak.currentStreak(),
                streak.longestStreak(),
                readiness.tracks() != null ? readiness.tracks().size() : 0,
                appsCount
        );
    }

    private AiConfigDto toAiConfigDto(AiConfig c) {
        return new AiConfigDto(
                c.getId(),
                c.getFeatureKey(),
                c.getModelName(),
                c.getFallbackModelName(),
                c.getTemperature(),
                c.getMaxOutputTokens(),
                c.getDailyUserLimit(),
                c.getSystemPromptOverride(),
                c.isEnabled(),
                c.getUpdatedBy(),
                c.getUpdatedAt()
        );
    }

    private Map<String, Long> initFunnelMap() {
        Map<String, Long> funnel = new LinkedHashMap<>();
        for (String stage : JobApplication.ALL_STAGES) {
            funnel.put(stage, 0L);
        }
        return funnel;
    }
}
