package com.placementcopilot.ai.service;

import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.dto.AiMentorAiPayload;
import com.placementcopilot.ai.dto.AiMentorBriefingDto;
import com.placementcopilot.ai.dto.MentorBriefingRequest;
import com.placementcopilot.ai.entity.AiEvaluation;
import com.placementcopilot.ai.entity.AiMessage;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.ai.repository.AiMessageRepository;
import com.placementcopilot.ai.repository.AiSessionRepository;
import com.placementcopilot.productivity.dto.DailyGoalsResponse;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.dto.WeeklySummaryDto;
import com.placementcopilot.productivity.service.ProductivityService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.TrackReadinessDto;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import com.placementcopilot.roadmap.service.RoadmapService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class AiMentorService {

    private final ProgressService progressService;
    private final RoadmapService roadmapService;
    private final ProductivityService productivityService;
    private final AiEvaluationRepository evaluationRepository;
    private final AiSessionRepository sessionRepository;
    private final AiMessageRepository messageRepository;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final StudentAiContextService studentAiContextService;
    private final AiDtoMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public AiMentorService(
            ProgressService progressService,
            RoadmapService roadmapService,
            ProductivityService productivityService,
            AiEvaluationRepository evaluationRepository,
            AiSessionRepository sessionRepository,
            AiMessageRepository messageRepository,
            PromptTemplateRegistry promptRegistry,
            AiExecutionService aiExecutionService,
            StudentAiContextService studentAiContextService,
            AiDtoMapper mapper,
            TransactionTemplate transactionTemplate
    ) {
        this.progressService = progressService;
        this.roadmapService = roadmapService;
        this.productivityService = productivityService;
        this.evaluationRepository = evaluationRepository;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.promptRegistry = promptRegistry;
        this.aiExecutionService = aiExecutionService;
        this.studentAiContextService = studentAiContextService;
        this.mapper = mapper;
        this.transactionTemplate = transactionTemplate;
    }

    public AiMentorBriefingDto generateBriefing(UUID userId, MentorBriefingRequest req) {
        String snapshot = assembleVerifiedStudentSnapshot(userId);
        String focusArea = req != null && StringUtils.hasText(req.focusArea())
                ? req.focusArea().trim()
                : "Overall placement readiness and daily consistency";

        String userPrompt = promptRegistry.wrapUntrustedBlock("student_snapshot", snapshot) + "\n\n"
                + promptRegistry.wrapUntrustedBlock("focus_area", focusArea);

        AiExecutionService.AiExecutionResult<AiMentorAiPayload> res = aiExecutionService.executeStructured(
                userId,
                "AI_MENTOR",
                userPrompt,
                GeminiResponseSchemas.aiMentorSchema(),
                AiMentorAiPayload.class
        );
        AiMentorAiPayload payload = res.payload();

        AiSession saved = transactionTemplate.execute(status -> {
            AiSession session = new AiSession();
            session.setUserId(userId);
            session.setSessionType(AiSession.TYPE_AI_MENTOR);
            session.setTitle("AI Mentor Briefing");
            session.setStatus(AiSession.STATUS_COMPLETED);
            session = sessionRepository.saveAndFlush(session);

            AiMessage msg = new AiMessage();
            msg.setSession(session);
            msg.setRole(AiMessage.ROLE_ASSISTANT);
            msg.setContent(payload.summary());
            msg.setStructuredPayload(mapper.writeJson(payload));
            msg.setSequenceNumber(1);
            messageRepository.saveAndFlush(msg);
            return session;
        });

        return new AiMentorBriefingDto(
                saved != null ? saved.getId() : null,
                payload.summary(),
                payload.priorityActions(),
                payload.weakTopics(),
                payload.streakAdvice(),
                payload.interviewReadinessTips(),
                saved != null ? saved.getCreatedAt() : Instant.now()
        );
    }

    private String assembleVerifiedStudentSnapshot(UUID userId) {
        ReadinessSummaryDto readiness = progressService.getReadinessSummary(userId);
        List<RecommendedTopicDto> recommended = roadmapService.getNextRecommended(userId);
        StreakSummaryDto streak = productivityService.getStreakSummary(userId);
        WeeklySummaryDto weekly = productivityService.getWeeklySummary(userId);
        DailyGoalsResponse todayGoals = productivityService.getGoalsForDate(userId, null);
        List<AiEvaluation> recentEvals = evaluationRepository
                .findByUserIdWithTopicOrderByCreatedAtDesc(userId, PageRequest.of(0, 5))
                .getContent();

        StringBuilder sb = new StringBuilder();
        sb.append("Overall Readiness: ").append(readiness.overallReadinessPercent()).append("% (")
                .append(readiness.completedUniqueTopicsCount()).append("/")
                .append(readiness.uniqueTopicsCount()).append(" unique topics completed)\n");

        if (!readiness.tracks().isEmpty()) {
            sb.append("Enrolled Tracks:\n");
            for (TrackReadinessDto t : readiness.tracks()) {
                sb.append("  - ").append(t.domainName()).append(": ")
                        .append(t.readinessPercent()).append("% (")
                        .append(t.completedTopics()).append("/").append(t.totalTopics()).append(" topics)\n");
            }
        }

        if (!recommended.isEmpty()) {
            sb.append("Next Recommended Unlocked Topics:\n");
            for (RecommendedTopicDto r : recommended) {
                sb.append("  - ").append(r.title()).append(" [").append(r.primaryDomainName())
                        .append(", status=").append(r.progressStatus())
                        .append(", subtopics=").append(r.completedSubtopics()).append("/").append(r.totalSubtopics())
                        .append("]\n");
            }
        }

        sb.append("Consistency & Streak (Timezone: ").append(streak.timezone()).append("):\n");
        sb.append("  - Current Streak: ").append(streak.currentStreak()).append(" days (Longest: ")
                .append(streak.longestStreak()).append(" days)\n");
        sb.append("  - Studied Today: ").append(streak.studiedToday())
                .append(" (Minutes today: ").append(streak.todayMinutes())
                .append(", Goals completed today: ").append(streak.todayGoalsCompleted()).append(")\n");
        sb.append("  - Last 7 Days: ").append(weekly.totalMinutes()).append(" total minutes across ")
                .append(weekly.activeDaysCount()).append("/7 active days (Avg ")
                .append(weekly.dailyAverageMinutes()).append(" min/day)\n");

        long coreDone = todayGoals.coreGoals().stream().filter(g -> g.completed()).count();
        sb.append("Today's Core Goals Completed: ").append(coreDone).append("/").append(todayGoals.coreGoals().size()).append("\n");

        if (!recentEvals.isEmpty()) {
            sb.append("Recent AI Answer Evaluations:\n");
            for (AiEvaluation e : recentEvals) {
                sb.append("  - Score: ").append(e.getOverallScore()).append("/100");
                if (e.getTopic() != null) {
                    sb.append(" (Topic: ").append(e.getTopic().getTitle()).append(")");
                }
                sb.append("\n");
            }
        }
        String studentContext = studentAiContextService.buildStudentContextBlock(userId, null, true, true);
        if (StringUtils.hasText(studentContext)) {
            sb.append("\n").append(studentContext).append("\n");
        }
        return sb.toString();
    }
}
