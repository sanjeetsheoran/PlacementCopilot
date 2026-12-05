package com.placementcopilot.resume.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.common.storage.LocalFileStorageService;
import com.placementcopilot.resume.dto.ResumeAnalysisDto;
import com.placementcopilot.resume.dto.ResumeAnalysisHistoryItemDto;
import com.placementcopilot.resume.dto.ResumeAnalyzerAiPayload;
import com.placementcopilot.resume.dto.ResumeDetailDto;
import com.placementcopilot.resume.dto.ResumeJdMatchDto;
import com.placementcopilot.resume.dto.ResumeSummaryDto;
import com.placementcopilot.resume.dto.SkillGapTopicMatchDto;
import com.placementcopilot.resume.entity.Resume;
import com.placementcopilot.resume.entity.ResumeAnalysis;
import com.placementcopilot.resume.repository.ResumeAnalysisRepository;
import com.placementcopilot.resume.repository.ResumeRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeService {

    private static final int PREVIEW_MAX_CHARS = 3000;

    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository analysisRepository;
    private final ResumeFileProcessor fileProcessor;
    private final LocalFileStorageService storageService;
    private final ResumeTopicMatcherService topicMatcherService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public ResumeService(
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository analysisRepository,
            ResumeFileProcessor fileProcessor,
            LocalFileStorageService storageService,
            ResumeTopicMatcherService topicMatcherService,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate
    ) {
        this.resumeRepository = resumeRepository;
        this.analysisRepository = analysisRepository;
        this.fileProcessor = fileProcessor;
        this.storageService = storageService;
        this.topicMatcherService = topicMatcherService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    public ResumeSummaryDto uploadResume(UUID userId, MultipartFile file, Boolean requestedPrimary) {
        ResumeFileProcessor.ProcessedResume processed = fileProcessor.process(file);
        String storageKey = storageService.storeUserFile(userId, processed.extension(), processed.bytes());

        try {
            Resume saved = transactionTemplate.execute(status -> {
                long existingCount = resumeRepository.countByUserId(userId);
                boolean makePrimary = existingCount == 0 || Boolean.TRUE.equals(requestedPrimary);
                if (makePrimary && existingCount > 0) {
                    resumeRepository.clearPrimaryForUser(userId);
                }

                Resume entity = new Resume();
                entity.setUserId(userId);
                entity.setOriginalFilename(processed.sanitizedFilename());
                entity.setStorageKey(storageKey);
                entity.setContentType(processed.contentType());
                entity.setFileSizeBytes(processed.fileSizeBytes());
                entity.setSha256Hash(processed.sha256Hash());
                entity.setExtractedText(processed.extractedText());
                entity.setPrimary(makePrimary);
                return resumeRepository.saveAndFlush(entity);
            });
            return toSummaryDto(saved);
        } catch (RuntimeException ex) {
            storageService.deleteIfExists(storageKey);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<ResumeSummaryDto> listResumes(UUID userId) {
        return resumeRepository.findByUserIdOrderByPrimaryDescCreatedAtDesc(userId).stream()
                .map(this::toSummaryDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeDetailDto getResumeDetail(UUID userId, UUID resumeId) {
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));

        String text = resume.getExtractedText();
        String preview = text.length() > PREVIEW_MAX_CHARS ? text.substring(0, PREVIEW_MAX_CHARS) + "..." : text;

        List<ResumeAnalysis> all = analysisRepository.findByResumeIdAndUserIdOrderByCreatedAtDesc(resumeId, userId);
        Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug =
                all.isEmpty() ? Map.of() : topicMatcherService.loadPublishedTopicsBySlug();
        List<ResumeAnalysisDto> atsList = new ArrayList<>();
        List<ResumeJdMatchDto> jdList = new ArrayList<>();

        for (ResumeAnalysis a : all) {
            if (ResumeAnalysis.TYPE_GENERAL_REVIEW.equals(a.getAnalysisType())) {
                atsList.add(toAtsDto(a, catalogBySlug));
            } else if (ResumeAnalysis.TYPE_JD_MATCH.equals(a.getAnalysisType())) {
                jdList.add(toJdMatchDto(a, catalogBySlug));
            }
        }

        return new ResumeDetailDto(toSummaryDto(resume), preview, atsList, jdList);
    }

    @Transactional(readOnly = true)
    public List<ResumeAnalysisHistoryItemDto> listAllAnalyses(UUID userId) {
        List<ResumeAnalysis> all = analysisRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (all.isEmpty()) {
            return List.of();
        }
        Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug =
                topicMatcherService.loadPublishedTopicsBySlug();
        List<ResumeAnalysisHistoryItemDto> items = new ArrayList<>(all.size());
        for (ResumeAnalysis a : all) {
            boolean isAts = ResumeAnalysis.TYPE_GENERAL_REVIEW.equals(a.getAnalysisType());
            boolean isJd = ResumeAnalysis.TYPE_JD_MATCH.equals(a.getAnalysisType());
            items.add(new ResumeAnalysisHistoryItemDto(
                    a.getId(),
                    a.getResume().getId(),
                    a.getResume().getOriginalFilename(),
                    a.getAnalysisType(),
                    a.getTargetRole(),
                    a.getCompanyName(),
                    a.getOverallScore(),
                    a.getMatchPercentage(),
                    a.getModelUsed(),
                    a.getCreatedAt(),
                    isAts ? toAtsDto(a, catalogBySlug) : null,
                    isJd ? toJdMatchDto(a, catalogBySlug) : null
            ));
        }
        return items;
    }

    @Transactional(readOnly = true)
    public DownloadedResume downloadResume(UUID userId, UUID resumeId) {
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        byte[] bytes = storageService.readBytes(resume.getStorageKey());
        return new DownloadedResume(resume.getOriginalFilename(), resume.getContentType(), bytes);
    }

    @Transactional
    public ResumeSummaryDto setPrimary(UUID userId, UUID resumeId) {
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
        if (!resume.isPrimary()) {
            resumeRepository.clearPrimaryForUser(userId);
            resume.setPrimary(true);
            resume = resumeRepository.saveAndFlush(resume);
        }
        return toSummaryDto(resume);
    }

    public void deleteResume(UUID userId, UUID resumeId) {
        String storageKeyToDelete = transactionTemplate.execute(status -> {
            Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
            boolean wasPrimary = resume.isPrimary();
            String storageKey = resume.getStorageKey();

            resumeRepository.delete(resume);
            resumeRepository.flush();

            if (wasPrimary) {
                resumeRepository.findFirstByUserIdAndIdNotOrderByCreatedAtDesc(userId, resumeId)
                        .ifPresent(next -> {
                            next.setPrimary(true);
                            resumeRepository.save(next);
                        });
            }
            return storageKey;
        });

        if (storageKeyToDelete != null) {
            storageService.deleteIfExists(storageKeyToDelete);
        }
    }

    public ResumeSummaryDto toSummaryDto(Resume r) {
        return new ResumeSummaryDto(
                r.getId(),
                r.getOriginalFilename(),
                r.getContentType(),
                r.getFileSizeBytes(),
                r.isPrimary(),
                r.getExtractedText() != null ? r.getExtractedText().length() : 0,
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }

    public ResumeAnalysisDto toAtsDto(ResumeAnalysis entity) {
        return toAtsDto(entity, topicMatcherService.loadPublishedTopicsBySlug());
    }

    public ResumeAnalysisDto toAtsDto(
            ResumeAnalysis entity,
            Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug
    ) {
        ResumeAnalyzerAiPayload payload = readJson(entity.getStructuredResultJson(), ResumeAnalyzerAiPayload.class);
        List<String> weaknesses = payload != null && payload.weaknesses() != null ? payload.weaknesses() : List.of();
        List<String> keywords = payload != null && payload.recommendedKeywords() != null
                ? payload.recommendedKeywords()
                : List.of();
        List<String> gapPhrases = new ArrayList<>(keywords.size() + weaknesses.size());
        gapPhrases.addAll(keywords);
        gapPhrases.addAll(weaknesses);
        List<SkillGapTopicMatchDto> gapMatches = topicMatcherService.matchSkillGapsToTopics(gapPhrases, catalogBySlug);
        List<ResumeJdMatchDto.RecommendedSyllabusTopicDto> recommendedTopics =
                topicMatcherService.deduplicateTopics(gapMatches, 6);

        return new ResumeAnalysisDto(
                entity.getId(),
                entity.getResume().getId(),
                entity.getTargetRole(),
                payload != null ? payload.atsScore() : entity.getOverallScore(),
                entity.getOverallScore(),
                payload != null ? payload.strengths() : List.of(),
                weaknesses,
                payload != null ? payload.missingSections() : List.of(),
                payload != null ? payload.bulletImprovements() : List.of(),
                keywords,
                payload != null ? payload.sectionFeedback() : List.of(),
                recommendedTopics,
                gapMatches,
                entity.getModelUsed(),
                entity.getCreatedAt()
        );
    }

    public ResumeJdMatchDto toJdMatchDto(ResumeAnalysis entity) {
        return toJdMatchDto(entity, topicMatcherService.loadPublishedTopicsBySlug());
    }

    public ResumeJdMatchDto toJdMatchDto(
            ResumeAnalysis entity,
            Map<String, ResumeJdMatchDto.RecommendedSyllabusTopicDto> catalogBySlug
    ) {
        ResumeAiService.StoredJdMatchPayload stored = readJson(
                entity.getStructuredResultJson(),
                ResumeAiService.StoredJdMatchPayload.class
        );
        List<String> missingSkills = stored != null && stored.missingSkills() != null ? stored.missingSkills() : List.of();
        List<SkillGapTopicMatchDto> gapMatches = topicMatcherService.matchSkillGapsToTopics(missingSkills, catalogBySlug);

        return new ResumeJdMatchDto(
                entity.getId(),
                entity.getResume().getId(),
                entity.getTargetRole(),
                entity.getCompanyName(),
                entity.getMatchPercentage() != null ? entity.getMatchPercentage() : 0,
                entity.getOverallScore(),
                stored != null && stored.matchedSkills() != null ? stored.matchedSkills() : List.of(),
                missingSkills,
                stored != null && stored.tailoredBullets() != null ? stored.tailoredBullets() : List.of(),
                stored != null && stored.recommendedTopics() != null ? stored.recommendedTopics() : List.of(),
                gapMatches,
                stored != null && stored.actionPlan() != null ? stored.actionPlan() : List.of(),
                entity.getModelUsed(),
                entity.getCreatedAt()
        );
    }

    private <T> T readJson(String raw, Class<T> clazz) {
        try {
            return objectMapper.readValue(raw, clazz);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    public record DownloadedResume(String filename, String contentType, byte[] bytes) {
    }
}
