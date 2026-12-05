package com.placementcopilot.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.dto.GenerateTopicBlueprintRequest;
import com.placementcopilot.ai.dto.TopicBlueprintAiPayload;
import com.placementcopilot.ai.dto.TopicStudyBlueprintDto;
import com.placementcopilot.ai.dto.UpdateTopicBlueprintNotesRequest;
import com.placementcopilot.ai.entity.UserTopicBlueprint;
import com.placementcopilot.ai.rag.dto.RagCitationDto;
import com.placementcopilot.ai.rag.service.RagRetrievalService;
import com.placementcopilot.ai.repository.UserTopicBlueprintRepository;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.LearningResource;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class TopicBlueprintService {

    private final DomainCatalogService domainCatalogService;
    private final RagRetrievalService ragRetrievalService;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final UserTopicBlueprintRepository blueprintRepository;
    private final StudentAiContextService studentAiContextService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public TopicBlueprintService(
            DomainCatalogService domainCatalogService,
            RagRetrievalService ragRetrievalService,
            PromptTemplateRegistry promptRegistry,
            AiExecutionService aiExecutionService,
            UserTopicBlueprintRepository blueprintRepository,
            StudentAiContextService studentAiContextService,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate
    ) {
        this.domainCatalogService = domainCatalogService;
        this.ragRetrievalService = ragRetrievalService;
        this.promptRegistry = promptRegistry;
        this.aiExecutionService = aiExecutionService;
        this.blueprintRepository = blueprintRepository;
        this.studentAiContextService = studentAiContextService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public Optional<TopicStudyBlueprintDto> getSavedBlueprint(UUID userId, UUID topicId) {
        Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);
        return blueprintRepository.findByUserIdAndTopicId(userId, topicId)
                .map(saved -> toDto(topic, saved));
    }

    public TopicStudyBlueprintDto generateBlueprint(
            UUID userId,
            UUID topicId,
            GenerateTopicBlueprintRequest request
    ) {
        Domain domain = request != null && request.domainId() != null
                ? domainCatalogService.getActiveDomainOrThrow(request.domainId())
                : null;
        Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);
        List<Subtopic> subtopics = domainCatalogService.getActiveSubtopicsForTopic(topicId);
        List<LearningResource> resources = domainCatalogService
                .getActiveResourcesByTopicIds(List.of(topicId))
                .getOrDefault(topicId, List.of());

        String ragQuery = studentAiContextService.buildEnrichedRagQuery(
                userId,
                topicId,
                buildRagQuery(domain, topic, subtopics)
        );
        RagRetrievalService.RagRetrievalContext ragCtx = ragRetrievalService.retrieveForQuery(
                userId,
                ragQuery,
                domain != null ? domain.getId() : null,
                topicId
        );
        String studentContext = studentAiContextService.buildStudentContextBlock(userId, topicId, false, false);

        String userPrompt = buildPrompt(domain, topic, subtopics, resources, ragCtx, studentContext);
        AiExecutionService.AiExecutionResult<TopicBlueprintAiPayload> result = aiExecutionService.executeStructured(
                userId,
                "TOPIC_BLUEPRINT",
                userPrompt,
                GeminiResponseSchemas.topicBlueprintSchema(),
                TopicBlueprintAiPayload.class
        );

        TopicBlueprintAiPayload payload = result.payload();
        List<RagCitationDto> verifiedCitations = ragRetrievalService.filterVerifiedCitations(
                payload.citedSourceIds(),
                ragCtx
        );
        List<String> verifiedSourceIds = verifiedCitations.stream()
                .map(RagCitationDto::sourceId)
                .toList();

        List<TopicStudyBlueprintDto.BlueprintStepDto> steps = payload.stepByStepPlan() == null
                ? List.of()
                : payload.stepByStepPlan().stream()
                        .map(s -> new TopicStudyBlueprintDto.BlueprintStepDto(
                                s.phaseLabel(),
                                s.focusSubtopics() != null ? s.focusSubtopics() : List.of(),
                                s.actionableTasks() != null ? s.actionableTasks() : List.of(),
                                s.estimatedDuration()
                        ))
                        .toList();

        List<TopicStudyBlueprintDto.BlueprintInterviewQuestionDto> questions =
                payload.topInterviewQuestions() == null
                        ? List.of()
                        : payload.topInterviewQuestions().stream()
                                .map(q -> new TopicStudyBlueprintDto.BlueprintInterviewQuestionDto(
                                        q.question(),
                                        q.answerHint()
                                ))
                                .toList();

        StoredBlueprintPayload storedPayload = new StoredBlueprintPayload(
                payload.overviewAndWhyItMatters(),
                steps,
                payload.mustKnowConcepts() != null ? payload.mustKnowConcepts() : List.of(),
                payload.practiceAndMiniProject(),
                questions,
                verifiedSourceIds,
                verifiedCitations,
                result.modelUsed()
        );

        String json = writeJson(storedPayload);
        Instant now = Instant.now();

        UserTopicBlueprint saved = transactionTemplate.execute(status -> {
            Topic topicRef = domainCatalogService.getActiveTopicOrThrow(topicId);
            UserTopicBlueprint entity = blueprintRepository.findByUserIdAndTopicId(userId, topicId)
                    .orElseGet(() -> {
                        UserTopicBlueprint created = new UserTopicBlueprint();
                        created.setUserId(userId);
                        created.setTopic(topicRef);
                        return created;
                    });
            entity.setBlueprintJson(json);
            entity.setGeneratedAt(now);
            return blueprintRepository.saveAndFlush(entity);
        });

        return toDto(topic, saved != null ? saved : new UserTopicBlueprint());
    }

    @Transactional
    public TopicStudyBlueprintDto updateNotes(
            UUID userId,
            UUID topicId,
            UpdateTopicBlueprintNotesRequest req
    ) {
        Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);
        String sanitizedNotes = req != null && req.notes() != null ? req.notes().trim() : "";

        UserTopicBlueprint entity = blueprintRepository.findByUserIdAndTopicId(userId, topicId)
                .orElseGet(() -> {
                    UserTopicBlueprint created = new UserTopicBlueprint();
                    created.setUserId(userId);
                    created.setTopic(topic);
                    created.setBlueprintJson(writeJson(StoredBlueprintPayload.empty()));
                    created.setGeneratedAt(Instant.now());
                    return created;
                });

        entity.setUserNotes(sanitizedNotes.isEmpty() ? null : sanitizedNotes);
        UserTopicBlueprint saved = blueprintRepository.saveAndFlush(entity);
        return toDto(topic, saved);
    }

    private TopicStudyBlueprintDto toDto(Topic topic, UserTopicBlueprint entity) {
        StoredBlueprintPayload stored = readJson(entity.getBlueprintJson());
        return new TopicStudyBlueprintDto(
                topic.getId(),
                topic.getTitle(),
                stored.overviewAndWhyItMatters(),
                stored.stepByStepPlan() != null ? stored.stepByStepPlan() : List.of(),
                stored.mustKnowConcepts() != null ? stored.mustKnowConcepts() : List.of(),
                stored.practiceAndMiniProject(),
                stored.topInterviewQuestions() != null ? stored.topInterviewQuestions() : List.of(),
                stored.citedSourceIds() != null ? stored.citedSourceIds() : List.of(),
                stored.verifiedCitations() != null ? stored.verifiedCitations() : List.of(),
                stored.modelUsed(),
                entity.getUserNotes(),
                entity.getGeneratedAt(),
                entity.getUpdatedAt()
        );
    }

    private String writeJson(StoredBlueprintPayload payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize study blueprint payload", ex);
        }
    }

    private StoredBlueprintPayload readJson(String raw) {
        if (!StringUtils.hasText(raw)) {
            return StoredBlueprintPayload.empty();
        }
        try {
            StoredBlueprintPayload parsed = objectMapper.readValue(raw, StoredBlueprintPayload.class);
            return parsed != null ? parsed : StoredBlueprintPayload.empty();
        } catch (JsonProcessingException ex) {
            return StoredBlueprintPayload.empty();
        }
    }

    private String buildRagQuery(Domain domain, Topic topic, List<Subtopic> subtopics) {
        String subtopicNames = subtopics.stream()
                .limit(6)
                .map(Subtopic::getTitle)
                .collect(Collectors.joining(", "));
        return (domain != null ? domain.getName() + " " : "")
                + topic.getTitle() + " "
                + (StringUtils.hasText(topic.getDescription()) ? topic.getDescription() + " " : "")
                + subtopicNames;
    }

    private String buildPrompt(
            Domain domain,
            Topic topic,
            List<Subtopic> subtopics,
            List<LearningResource> resources,
            RagRetrievalService.RagRetrievalContext ragCtx,
            String studentContext
    ) {
        StringBuilder topicCtx = new StringBuilder();
        if (domain != null) {
            topicCtx.append("Track: ").append(domain.getName()).append("\n");
        }
        topicCtx.append("Topic: ").append(topic.getTitle())
                .append(" (Difficulty: ").append(topic.getDifficulty())
                .append(", Estimated Hours: ").append(topic.getEstimatedHours()).append(")\n");
        if (StringUtils.hasText(topic.getDescription())) {
            topicCtx.append("Description: ").append(topic.getDescription()).append("\n");
        }

        StringBuilder subtopicBlock = new StringBuilder();
        for (int i = 0; i < subtopics.size(); i++) {
            Subtopic s = subtopics.get(i);
            subtopicBlock.append(i + 1).append(". ").append(s.getTitle())
                    .append(" (~").append(s.getEstimatedMinutes()).append("m)");
            if (StringUtils.hasText(s.getDescription())) {
                subtopicBlock.append(" — ").append(s.getDescription());
            }
            subtopicBlock.append("\n");
        }

        StringBuilder resourceBlock = new StringBuilder();
        for (LearningResource r : resources) {
            resourceBlock.append("- [").append(r.getResourceType()).append("] ")
                    .append(r.getTitle()).append(" (").append(r.getDifficulty()).append(")\n");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(promptRegistry.wrapUntrustedBlock("topic_context", topicCtx.toString().trim())).append("\n\n");
        if (StringUtils.hasText(studentContext)) {
            sb.append(promptRegistry.wrapUntrustedBlock("student_context", studentContext)).append("\n\n");
        }
        if (!subtopicBlock.isEmpty()) {
            sb.append(promptRegistry.wrapUntrustedBlock("subtopics", subtopicBlock.toString().trim())).append("\n\n");
        }
        if (!resourceBlock.isEmpty()) {
            sb.append(promptRegistry.wrapUntrustedBlock("curated_resources", resourceBlock.toString().trim())).append("\n\n");
        }
        if (ragCtx != null && ragCtx.hasSources()) {
            sb.append(promptRegistry.wrapUntrustedBlock("rag_sources", ragCtx.formattedSourcesBlock())).append("\n\n");
        }
        sb.append(promptRegistry.wrapUntrustedBlock(
                "user_request",
                "Create a structured, step-by-step placement study blueprint for mastering '"
                        + topic.getTitle() + "' using these sequential subtopics and grounded study references."
        ));
        return sb.toString();
    }

    public record StoredBlueprintPayload(
            String overviewAndWhyItMatters,
            List<TopicStudyBlueprintDto.BlueprintStepDto> stepByStepPlan,
            List<String> mustKnowConcepts,
            String practiceAndMiniProject,
            List<TopicStudyBlueprintDto.BlueprintInterviewQuestionDto> topInterviewQuestions,
            List<String> citedSourceIds,
            List<RagCitationDto> verifiedCitations,
            String modelUsed
    ) {
        static StoredBlueprintPayload empty() {
            return new StoredBlueprintPayload(null, List.of(), List.of(), null, List.of(), List.of(), List.of(), null);
        }
    }
}
