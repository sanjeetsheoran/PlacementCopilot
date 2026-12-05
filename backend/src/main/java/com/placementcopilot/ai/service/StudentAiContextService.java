package com.placementcopilot.ai.service;

import com.placementcopilot.ai.dto.AiEvaluationDto;
import com.placementcopilot.ai.entity.AiEvaluation;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.application.entity.JobApplication;
import com.placementcopilot.application.repository.JobApplicationRepository;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.TrackReadinessDto;
import com.placementcopilot.progress.entity.UserSubtopicProgress;
import com.placementcopilot.progress.repository.UserSubtopicProgressRepository;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.resume.entity.Resume;
import com.placementcopilot.resume.repository.ResumeRepository;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import com.placementcopilot.roadmap.service.RoadmapService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class StudentAiContextService {

    private static final int MAX_RESUME_SNIPPET_CHARS = 1400;

    private final DomainCatalogService domainCatalogService;
    private final UserSubtopicProgressRepository subtopicProgressRepository;
    private final ProgressService progressService;
    private final RoadmapService roadmapService;
    private final AiEvaluationRepository evaluationRepository;
    private final ResumeRepository resumeRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final AiDtoMapper mapper;

    public StudentAiContextService(
            DomainCatalogService domainCatalogService,
            UserSubtopicProgressRepository subtopicProgressRepository,
            ProgressService progressService,
            RoadmapService roadmapService,
            AiEvaluationRepository evaluationRepository,
            ResumeRepository resumeRepository,
            JobApplicationRepository jobApplicationRepository,
            AiDtoMapper mapper
    ) {
        this.domainCatalogService = domainCatalogService;
        this.subtopicProgressRepository = subtopicProgressRepository;
        this.progressService = progressService;
        this.roadmapService = roadmapService;
        this.evaluationRepository = evaluationRepository;
        this.resumeRepository = resumeRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public TopicSubtopicState loadTopicSubtopicState(UUID userId, UUID topicId) {
        if (topicId == null) {
            return TopicSubtopicState.empty();
        }
        List<Subtopic> subtopics = domainCatalogService.getActiveSubtopicsForTopic(topicId);
        if (subtopics.isEmpty()) {
            return TopicSubtopicState.empty();
        }

        Set<UUID> completedIds = userId == null
                ? Set.of()
                : subtopicProgressRepository.findByUserIdAndSubtopicIdIn(
                                userId,
                                subtopics.stream().map(Subtopic::getId).toList()
                        ).stream()
                        .filter(UserSubtopicProgress::isCompleted)
                        .map(usp -> usp.getSubtopic().getId())
                        .collect(Collectors.toSet());

        List<String> completed = new ArrayList<>();
        List<String> remaining = new ArrayList<>();
        List<String> remainingDetails = new ArrayList<>();

        for (Subtopic s : subtopics) {
            if (completedIds.contains(s.getId())) {
                completed.add(s.getTitle());
            } else {
                remaining.add(s.getTitle());
                String detail = s.getTitle() + " (~" + s.getEstimatedMinutes() + "m)";
                if (StringUtils.hasText(s.getDescription())) {
                    detail += " - " + s.getDescription();
                }
                remainingDetails.add(detail);
            }
        }
        return new TopicSubtopicState(completed, remaining, remainingDetails);
    }

    @Transactional(readOnly = true)
    public String buildEnrichedRagQuery(UUID userId, UUID topicId, String baseQuery) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(baseQuery)) {
            sb.append(baseQuery.trim());
        }
        if (topicId != null) {
            try {
                Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);
                if (!sb.toString().toLowerCase().contains(topic.getTitle().toLowerCase())) {
                    if (!sb.isEmpty()) sb.append(' ');
                    sb.append(topic.getTitle());
                }
                TopicSubtopicState state = loadTopicSubtopicState(userId, topicId);
                List<String> focusSubs = state.remainingSubtopics().isEmpty()
                        ? state.completedSubtopics()
                        : state.remainingSubtopics();
                if (!focusSubs.isEmpty()) {
                    sb.append(' ').append(focusSubs.stream().limit(4).collect(Collectors.joining(" ")));
                }
            } catch (Exception ignored) {
                // Keep baseQuery cleanly if topic lookup is unavailable
            }
        }
        return sb.toString().trim();
    }

    @Transactional(readOnly = true)
    public String buildStudentContextBlock(
            UUID userId,
            UUID topicId,
            boolean includeResume,
            boolean includePipeline
    ) {
        if (userId == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder();

        if (topicId != null) {
            TopicSubtopicState subState = loadTopicSubtopicState(userId, topicId);
            if (!subState.completedSubtopics().isEmpty() || !subState.remainingSubtopics().isEmpty()) {
                sb.append("Target Topic Subtopic Mastery:\n");
                sb.append("  - Completed (").append(subState.completedSubtopics().size()).append("): ")
                        .append(subState.completedSubtopics().isEmpty()
                                ? "None yet"
                                : String.join(", ", subState.completedSubtopics()))
                        .append("\n");
                sb.append("  - Remaining / Incomplete Priority (").append(subState.remainingSubtopics().size()).append("): ")
                        .append(subState.remainingSubtopics().isEmpty()
                                ? "All subtopics completed (focus on deep edge cases and mock drills)"
                                : String.join(" | ", subState.remainingDetails().stream().limit(6).toList()))
                        .append("\n");
            }
        }

        ReadinessSummaryDto readiness = safeReadiness(userId);
        if (readiness != null && !readiness.tracks().isEmpty()) {
            List<TrackReadinessDto> lowestTracks = readiness.tracks().stream()
                    .sorted(Comparator.comparing(TrackReadinessDto::readinessPercent))
                    .limit(3)
                    .toList();
            sb.append("Overall Readiness: ").append(readiness.overallReadinessPercent()).append("% | Weakest Tracks: ")
                    .append(lowestTracks.stream()
                            .map(t -> t.domainName() + " (" + t.readinessPercent() + "%)")
                            .collect(Collectors.joining(", ")))
                    .append("\n");
        }

        List<RecommendedTopicDto> nextTopics = safeRecommendedTopics(userId);
        if (!nextTopics.isEmpty()) {
            sb.append("Incomplete / Next Priority Roadmap Topics: ")
                    .append(nextTopics.stream()
                            .limit(3)
                            .map(t -> t.title() + " (" + t.completedSubtopics() + "/" + t.totalSubtopics() + " done)")
                            .collect(Collectors.joining("; ")))
                    .append("\n");
        }

        List<AiEvaluation> recentEvals = evaluationRepository
                .findByUserIdWithTopicOrderByCreatedAtDesc(userId, PageRequest.of(0, 4))
                .getContent();
        if (!recentEvals.isEmpty()) {
            sb.append("Recent Evaluation Weaknesses & Missed Concepts:\n");
            for (AiEvaluation e : recentEvals) {
                AiEvaluationDto dto = mapper.toEvaluationDto(e);
                sb.append("  - Score ").append(dto.overallScore()).append("/100");
                if (StringUtils.hasText(dto.topicTitle())) {
                    sb.append(" [").append(dto.topicTitle()).append("]");
                }
                List<String> lowAxes = new ArrayList<>();
                if (dto.rubricScores().accuracy() < 18) lowAxes.add("accuracy=" + dto.rubricScores().accuracy() + "/25");
                if (dto.rubricScores().completeness() < 18) lowAxes.add("completeness=" + dto.rubricScores().completeness() + "/25");
                if (dto.rubricScores().clarity() < 18) lowAxes.add("clarity=" + dto.rubricScores().clarity() + "/25");
                if (dto.rubricScores().depth() < 18) lowAxes.add("depth=" + dto.rubricScores().depth() + "/25");
                if (!lowAxes.isEmpty()) {
                    sb.append(" (Low rubric: ").append(String.join(", ", lowAxes)).append(")");
                }
                if (!dto.gaps().isEmpty()) {
                    sb.append(" -> Gaps: ").append(String.join("; ", dto.gaps().stream().limit(2).toList()));
                }
                sb.append("\n");
            }
        }

        if (includeResume) {
            List<Resume> resumes = resumeRepository.findByUserIdOrderByPrimaryDescCreatedAtDesc(userId);
            if (!resumes.isEmpty()) {
                Resume primary = resumes.get(0);
                String raw = primary.getExtractedText() == null ? "" : primary.getExtractedText().replaceAll("\\s+", " ").trim();
                String snippet = raw.length() > MAX_RESUME_SNIPPET_CHARS
                        ? raw.substring(0, MAX_RESUME_SNIPPET_CHARS) + "..."
                        : raw;
                sb.append("Latest Resume Snapshot (").append(primary.getOriginalFilename()).append("): ")
                        .append(snippet).append("\n");
            }
        }

        if (includePipeline) {
            List<JobApplication> apps = jobApplicationRepository.findAllByUserIdWithRelations(userId);
            if (!apps.isEmpty()) {
                Map<String, Long> byStage = new LinkedHashMap<>();
                for (JobApplication app : apps) {
                    byStage.merge(app.getStage(), 1L, Long::sum);
                }
                sb.append("Active Job Pipeline (").append(apps.size()).append(" total): ")
                        .append(byStage.entrySet().stream()
                                .map(e -> e.getKey() + "=" + e.getValue())
                                .collect(Collectors.joining(", ")))
                        .append("\n");
            }
        }

        return sb.toString().trim();
    }

    private ReadinessSummaryDto safeReadiness(UUID userId) {
        try {
            return progressService.getReadinessSummary(userId);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<RecommendedTopicDto> safeRecommendedTopics(UUID userId) {
        try {
            return roadmapService.getNextRecommended(userId);
        } catch (Exception ex) {
            return List.of();
        }
    }

    public record TopicSubtopicState(
            List<String> completedSubtopics,
            List<String> remainingSubtopics,
            List<String> remainingDetails
    ) {
        public static TopicSubtopicState empty() {
            return new TopicSubtopicState(List.of(), List.of(), List.of());
        }
    }
}
