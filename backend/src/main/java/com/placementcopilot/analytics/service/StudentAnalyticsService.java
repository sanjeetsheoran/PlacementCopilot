package com.placementcopilot.analytics.service;

import com.placementcopilot.ai.entity.AiEvaluation;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.analytics.dto.StudentActivityTrendDto;
import com.placementcopilot.analytics.dto.StudentDashboardOverviewDto;
import com.placementcopilot.application.entity.JobApplication;
import com.placementcopilot.application.repository.JobApplicationRepository;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.notification.service.NotificationService;
import com.placementcopilot.productivity.dto.DailyGoalsResponse;
import com.placementcopilot.productivity.dto.HeatmapDayDto;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.dto.WeeklySummaryDto;
import com.placementcopilot.productivity.service.ProductivityService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.resume.entity.Resume;
import com.placementcopilot.resume.entity.ResumeAnalysis;
import com.placementcopilot.resume.repository.ResumeAnalysisRepository;
import com.placementcopilot.resume.repository.ResumeRepository;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import com.placementcopilot.roadmap.service.RoadmapService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentAnalyticsService {

    private final ProgressService progressService;
    private final RoadmapService roadmapService;
    private final ProductivityService productivityService;
    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final AiEvaluationRepository aiEvaluationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final NotificationService notificationService;

    public StudentAnalyticsService(
            ProgressService progressService,
            RoadmapService roadmapService,
            ProductivityService productivityService,
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            AiEvaluationRepository aiEvaluationRepository,
            JobApplicationRepository jobApplicationRepository,
            NotificationService notificationService
    ) {
        this.progressService = progressService;
        this.roadmapService = roadmapService;
        this.productivityService = productivityService;
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.aiEvaluationRepository = aiEvaluationRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public StudentDashboardOverviewDto getStudentOverview(UUID userId) {
        ReadinessSummaryDto readiness = progressService.getReadinessSummary(userId);
        List<RecommendedTopicDto> recommended = roadmapService.getNextRecommended(userId);
        StreakSummaryDto streak = productivityService.getStreakSummary(userId);
        WeeklySummaryDto weekly = productivityService.getWeeklySummary(userId);
        DailyGoalsResponse todayGoals = productivityService.getGoalsForDate(userId, null);

        int coreCompleted = (int) todayGoals.coreGoals().stream().filter(g -> g.completed()).count();
        int coreTotal = todayGoals.coreGoals().size();

        // Resumes + latest ATS & JD match scores
        List<Resume> resumes = resumeRepository.findByUserIdOrderByPrimaryDescCreatedAtDesc(userId);
        ResumeAnalysis latestAts = null;
        ResumeAnalysis latestJd = null;
        for (Resume r : resumes) {
            List<ResumeAnalysis> analyses = resumeAnalysisRepository.findByResumeIdAndUserIdOrderByCreatedAtDesc(r.getId(), userId);
            for (ResumeAnalysis a : analyses) {
                if (ResumeAnalysis.TYPE_GENERAL_REVIEW.equals(a.getAnalysisType())) {
                    if (latestAts == null || a.getCreatedAt().isAfter(latestAts.getCreatedAt())) {
                        latestAts = a;
                    }
                } else if (ResumeAnalysis.TYPE_JD_MATCH.equals(a.getAnalysisType())) {
                    if (latestJd == null || a.getCreatedAt().isAfter(latestJd.getCreatedAt())) {
                        latestJd = a;
                    }
                }
            }
        }

        // AI Evaluations
        Page<AiEvaluation> evalPage = aiEvaluationRepository.findByUserIdWithTopicOrderByCreatedAtDesc(
                userId, PageRequest.of(0, 100)
        );
        long totalEvals = evalPage.getTotalElements();
        BigDecimal avgEvalScore = null;
        if (!evalPage.getContent().isEmpty()) {
            BigDecimal sum = evalPage.getContent().stream()
                    .map(AiEvaluation::getOverallScore)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            avgEvalScore = sum.divide(BigDecimal.valueOf(evalPage.getContent().size()), 1, RoundingMode.HALF_UP);
        }

        // Application funnel across all 6 stages
        Map<String, Long> funnel = new LinkedHashMap<>();
        for (String stage : JobApplication.ALL_STAGES) {
            funnel.put(stage, 0L);
        }
        List<JobApplication> apps = jobApplicationRepository.findAllByUserIdWithRelations(userId);
        for (JobApplication app : apps) {
            funnel.merge(app.getStage(), 1L, Long::sum);
        }

        long unreadNotifs = notificationService.getUnreadCount(userId).unreadCount();

        return new StudentDashboardOverviewDto(
                readiness,
                streak.currentStreak(),
                streak.longestStreak(),
                streak.studiedToday(),
                streak.todayMinutes(),
                coreCompleted,
                coreTotal,
                weekly.totalMinutes(),
                weekly.dailyAverageMinutes(),
                weekly.activeDaysCount(),
                resumes.size(),
                latestAts != null ? latestAts.getOverallScore() : null,
                latestJd != null ? latestJd.getMatchPercentage() : null,
                totalEvals,
                avgEvalScore,
                unreadNotifs,
                funnel,
                apps.size(),
                recommended
        );
    }

    @Transactional(readOnly = true)
    public StudentActivityTrendDto getActivityTrend(UUID userId, int days) {
        if (days < 7 || days > 90) {
            throw new BadRequestException("INVALID_TREND_DAYS", "days must be between 7 and 90");
        }

        List<HeatmapDayDto> studyDays = productivityService.getHeatmap(userId, days);
        StreakSummaryDto streak = productivityService.getStreakSummary(userId);
        ZoneId zoneId = ZoneId.of(streak.timezone());
        LocalDate startDate = studyDays.isEmpty() ? streak.todayDate() : studyDays.get(0).date();
        LocalDate endDate = studyDays.isEmpty() ? streak.todayDate() : studyDays.get(studyDays.size() - 1).date();

        Instant sinceInstant = startDate.atStartOfDay(zoneId).toInstant();
        Map<LocalDate, Integer> appsByDate = new HashMap<>();
        for (JobApplication app : jobApplicationRepository.findByUserIdAndCreatedAtGreaterThanEqual(userId, sinceInstant)) {
            LocalDate createdLocalDate = LocalDate.ofInstant(app.getCreatedAt(), zoneId);
            appsByDate.merge(createdLocalDate, 1, Integer::sum);
        }

        List<StudentActivityTrendDto.TrendPoint> points = studyDays.stream()
                .sorted(Comparator.comparing(HeatmapDayDto::date))
                .map(d -> new StudentActivityTrendDto.TrendPoint(
                        d.date(),
                        d.minutesStudied(),
                        d.goalsCompleted(),
                        appsByDate.getOrDefault(d.date(), 0)
                ))
                .toList();

        return new StudentActivityTrendDto(startDate, endDate, streak.timezone(), days, points);
    }
}
