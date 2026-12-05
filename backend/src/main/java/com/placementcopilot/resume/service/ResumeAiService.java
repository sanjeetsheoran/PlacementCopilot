package com.placementcopilot.resume.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.service.PromptTemplateRegistry;
import com.placementcopilot.ai.service.StudentAiContextService;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.resume.dto.AnalyzeResumeRequest;
import com.placementcopilot.resume.dto.JdMatcherAiPayload;
import com.placementcopilot.resume.dto.MatchJdRequest;
import com.placementcopilot.resume.dto.ResumeAnalysisDto;
import com.placementcopilot.resume.dto.ResumeAnalyzerAiPayload;
import com.placementcopilot.resume.dto.ResumeJdMatchDto;
import com.placementcopilot.resume.entity.Resume;
import com.placementcopilot.resume.entity.ResumeAnalysis;
import com.placementcopilot.resume.repository.ResumeAnalysisRepository;
import com.placementcopilot.resume.repository.ResumeRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class ResumeAiService {

    private static final int MAX_RESUME_AI_CHARS = 25_000;

    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository analysisRepository;
    private final ResumeService resumeService;
    private final DomainEnrollmentService domainEnrollmentService;
    private final ResumeTopicMatcherService topicMatcherService;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final StudentAiContextService studentAiContextService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public ResumeAiService(
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository analysisRepository,
            ResumeService resumeService,
            DomainEnrollmentService domainEnrollmentService,
            ResumeTopicMatcherService topicMatcherService,
            PromptTemplateRegistry promptRegistry,
            AiExecutionService aiExecutionService,
            StudentAiContextService studentAiContextService,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate
    ) {
        this.resumeRepository = resumeRepository;
        this.analysisRepository = analysisRepository;
        this.resumeService = resumeService;
        this.domainEnrollmentService = domainEnrollmentService;
        this.topicMatcherService = topicMatcherService;
        this.promptRegistry = promptRegistry;
        this.aiExecutionService = aiExecutionService;
        this.studentAiContextService = studentAiContextService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    public ResumeAnalysisDto analyzeResume(UUID userId, UUID resumeId, AnalyzeResumeRequest req) {
        AtsContext ctx = transactionTemplate.execute(status -> {
            Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
            String enrolled = domainEnrollmentService.getMyDomains(userId).stream()
                    .map(d -> d.name())
                    .collect(Collectors.joining(", "));
            return new AtsContext(truncateResume(resume.getExtractedText()), enrolled);
        });
        if (ctx == null) {
            throw new ResourceNotFoundException("Resume not found");
        }

        String targetRole = req != null && StringUtils.hasText(req.targetRole()) ? req.targetRole().trim() : null;
        String targetBlock = "Target Role: " + (targetRole != null ? targetRole : "Software Engineer / Placement Candidate")
                + "\nEnrolled Domains: " + (StringUtils.hasText(ctx.enrolledDomains()) ? ctx.enrolledDomains() : "Common Foundation");

        String studentContext = studentAiContextService.buildStudentContextBlock(userId, null, false, true);
        String userPrompt = promptRegistry.wrapUntrustedBlock("target_context", targetBlock) + "\n\n"
                + (StringUtils.hasText(studentContext)
                        ? promptRegistry.wrapUntrustedBlock("student_context", studentContext) + "\n\n"
                        : "")
                + promptRegistry.wrapUntrustedBlock("student_resume", ctx.resumeText());

        AiExecutionService.AiExecutionResult<ResumeAnalyzerAiPayload> res = aiExecutionService.executeStructured(
                userId,
                "RESUME_ANALYZER",
                userPrompt,
                GeminiResponseSchemas.resumeAnalyzerSchema(),
                ResumeAnalyzerAiPayload.class
        );

        ResumeAnalyzerAiPayload payload = res.payload();
        ResumeAnalysis saved = transactionTemplate.execute(status -> {
            Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
            ResumeAnalysis analysis = new ResumeAnalysis();
            analysis.setUserId(userId);
            analysis.setResume(resume);
            analysis.setAnalysisType(ResumeAnalysis.TYPE_GENERAL_REVIEW);
            analysis.setTargetRole(targetRole);
            analysis.setOverallScore(payload.overallScore());
            analysis.setMatchPercentage(null);
            analysis.setStructuredResultJson(writeJson(payload));
            analysis.setModelUsed(res.modelUsed());
            return analysisRepository.saveAndFlush(analysis);
        });

        return resumeService.toAtsDto(saved);
    }

    public ResumeJdMatchDto matchJobDescription(UUID userId, UUID resumeId, MatchJdRequest req) {
        JdContext ctx = transactionTemplate.execute(status -> {
            Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
            Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug = loadPublishedTopicsBySlug();
            return new JdContext(truncateResume(resume.getExtractedText()), catalogBySlug);
        });
        if (ctx == null) {
            throw new ResourceNotFoundException("Resume not found");
        }

        String targetRole = StringUtils.hasText(req.targetRole()) ? req.targetRole().trim() : null;
        String companyName = StringUtils.hasText(req.companyName()) ? req.companyName().trim() : null;

        String catalogBlock = ctx.topicsBySlug().values().stream()
                .map(t -> t.slug() + " | " + t.title() + " (" + t.domainName() + ")")
                .collect(Collectors.joining("\n"));

        StringBuilder meta = new StringBuilder();
        if (targetRole != null) meta.append("Target Role: ").append(targetRole).append("\n");
        if (companyName != null) meta.append("Company: ").append(companyName).append("\n");

        String studentContext = studentAiContextService.buildStudentContextBlock(userId, null, false, true);
        String userPrompt = (meta.length() > 0 ? promptRegistry.wrapUntrustedBlock("target_context", meta.toString()) + "\n\n" : "")
                + (StringUtils.hasText(studentContext)
                        ? promptRegistry.wrapUntrustedBlock("student_context", studentContext) + "\n\n"
                        : "")
                + promptRegistry.wrapUntrustedBlock("student_resume", ctx.resumeText()) + "\n\n"
                + promptRegistry.wrapUntrustedBlock("job_description", req.jobDescriptionText().trim()) + "\n\n"
                + promptRegistry.wrapUntrustedBlock("syllabus_topics", catalogBlock);

        AiExecutionService.AiExecutionResult<JdMatcherAiPayload> res = aiExecutionService.executeStructured(
                userId,
                "JD_MATCHER",
                userPrompt,
                GeminiResponseSchemas.jdMatcherSchema(),
                JdMatcherAiPayload.class
        );
        JdMatcherAiPayload payload = res.payload();

        List<ResumeJdMatchDto.RecommendedSyllabusTopicDto> mappedTopics = resolveRecommendedTopics(
                payload.recommendedTopicSlugs(),
                payload.missingSkills(),
                ctx.topicsBySlug()
        );

        StoredJdMatchPayload stored = new StoredJdMatchPayload(
                payload.matchedSkills(),
                payload.missingSkills(),
                payload.tailoredBullets(),
                mappedTopics,
                payload.actionPlan()
        );

        String trimmedJd = req.jobDescriptionText().trim();
        ResumeAnalysis saved = transactionTemplate.execute(status -> {
            Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
            ResumeAnalysis analysis = new ResumeAnalysis();
            analysis.setUserId(userId);
            analysis.setResume(resume);
            analysis.setAnalysisType(ResumeAnalysis.TYPE_JD_MATCH);
            analysis.setTargetRole(targetRole);
            analysis.setCompanyName(companyName);
            analysis.setJobDescriptionText(trimmedJd);
            analysis.setOverallScore(payload.overallScore());
            analysis.setMatchPercentage(payload.matchPercentage());
            analysis.setStructuredResultJson(writeJson(stored));
            analysis.setModelUsed(res.modelUsed());
            return analysisRepository.saveAndFlush(analysis);
        });

        return resumeService.toJdMatchDto(saved);
    }

    private Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> loadPublishedTopicsBySlug() {
        return topicMatcherService.loadPublishedTopicsBySlug();
    }

    private List<ResumeJdMatchDto.RecommendedSyllabusTopicDto> resolveRecommendedTopics(
            List<String> requestedSlugs,
            List<String> missingSkills,
            Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug
    ) {
        Map<UUID, ResumeJdMatchDto.RecommendedSyllabusTopicDto> matched = new LinkedHashMap<>();
        if (requestedSlugs != null) {
            for (String rawSlug : requestedSlugs) {
                if (!StringUtils.hasText(rawSlug)) continue;
                ResumeJdMatchDto.RecommendedSyllabusTopicDto found = catalogBySlug.get(rawSlug.trim().toLowerCase(Locale.ROOT));
                if (found != null) {
                    matched.putIfAbsent(found.topicId(), found);
                }
            }
        }
        // Fallback keyword matching when model returns non-matching slugs
        if (matched.isEmpty()) {
            var gapMatches = topicMatcherService.matchSkillGapsToTopics(missingSkills, catalogBySlug);
            for (ResumeJdMatchDto.RecommendedSyllabusTopicDto topic : topicMatcherService.deduplicateTopics(gapMatches, 6)) {
                matched.putIfAbsent(topic.topicId(), topic);
            }
        }
        return new ArrayList<>(matched.values());
    }

    private String truncateResume(String text) {
        if (text == null) return "";
        return text.length() > MAX_RESUME_AI_CHARS ? text.substring(0, MAX_RESUME_AI_CHARS) : text;
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize resume analysis JSON", ex);
        }
    }

    private record AtsContext(String resumeText, String enrolledDomains) {
    }

    private record JdContext(
            String resumeText,
            Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> topicsBySlug
    ) {
    }

    public record StoredJdMatchPayload(
            List<String> matchedSkills,
            List<String> missingSkills,
            List<JdMatcherAiPayload.TailoredBullet> tailoredBullets,
            List<ResumeJdMatchDto.RecommendedSyllabusTopicDto> recommendedTopics,
            List<String> actionPlan
    ) {
    }
}
