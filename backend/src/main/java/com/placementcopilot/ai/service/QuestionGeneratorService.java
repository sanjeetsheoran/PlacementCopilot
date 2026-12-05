package com.placementcopilot.ai.service;

import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.dto.GenerateQuestionsRequest;
import com.placementcopilot.ai.dto.GeneratedQuestionsAiPayload;
import com.placementcopilot.ai.dto.GeneratedQuestionsDto;
import com.placementcopilot.ai.entity.AiMessage;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.rag.dto.RagCitationDto;
import com.placementcopilot.ai.rag.service.RagRetrievalService;
import com.placementcopilot.ai.repository.AiMessageRepository;
import com.placementcopilot.ai.repository.AiSessionRepository;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class QuestionGeneratorService {

    private final AiSessionRepository sessionRepository;
    private final AiMessageRepository messageRepository;
    private final DomainCatalogService domainCatalogService;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final RagRetrievalService ragRetrievalService;
    private final StudentAiContextService studentAiContextService;
    private final AiDtoMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public QuestionGeneratorService(
            AiSessionRepository sessionRepository,
            AiMessageRepository messageRepository,
            DomainCatalogService domainCatalogService,
            PromptTemplateRegistry promptRegistry,
            AiExecutionService aiExecutionService,
            RagRetrievalService ragRetrievalService,
            StudentAiContextService studentAiContextService,
            AiDtoMapper mapper,
            TransactionTemplate transactionTemplate
    ) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.domainCatalogService = domainCatalogService;
        this.promptRegistry = promptRegistry;
        this.aiExecutionService = aiExecutionService;
        this.ragRetrievalService = ragRetrievalService;
        this.studentAiContextService = studentAiContextService;
        this.mapper = mapper;
        this.transactionTemplate = transactionTemplate;
    }

    public GeneratedQuestionsDto generateQuestions(UUID userId, GenerateQuestionsRequest req) {
        Domain domain = req.domainId() != null
                ? domainCatalogService.getActiveDomainOrThrow(req.domainId())
                : null;
        Topic topic = domainCatalogService.getActiveTopicOrThrow(req.topicId());
        Subtopic subtopic = req.subtopicId() != null
                ? domainCatalogService.getActiveSubtopicOrThrow(req.subtopicId())
                : null;

        List<Subtopic> activeSubtopics = domainCatalogService.getActiveSubtopicsForTopic(topic.getId());

        StringBuilder topicContext = new StringBuilder();
        if (domain != null) {
            topicContext.append("Domain: ").append(domain.getName()).append("\n");
        }
        topicContext.append("Topic: ").append(topic.getTitle()).append("\n");
        if (StringUtils.hasText(topic.getDescription())) {
            topicContext.append("Description: ").append(topic.getDescription()).append("\n");
        }
        if (subtopic != null) {
            topicContext.append("Focus Subtopic: ").append(subtopic.getTitle()).append("\n");
        } else if (!activeSubtopics.isEmpty()) {
            topicContext.append("Subtopics: ")
                    .append(activeSubtopics.stream().map(Subtopic::getTitle).collect(Collectors.joining(", ")))
                    .append("\n");
        }

        String paramsBlock = "Question Type: " + req.questionType() + "\n"
                + "Difficulty: " + req.difficulty() + "\n"
                + "Exact Count: " + req.count();

        String baseQuery = topic.getTitle() + (subtopic != null ? " " + subtopic.getTitle() : "") + " " + req.questionType();
        String queryText = studentAiContextService.buildEnrichedRagQuery(userId, req.topicId(), baseQuery);
        RagRetrievalService.RagRetrievalContext ragCtx = ragRetrievalService.retrieveForQuery(
                userId,
                queryText,
                req.domainId(),
                req.topicId()
        );
        String studentContext = studentAiContextService.buildStudentContextBlock(userId, req.topicId(), false, false);

        StringBuilder promptBuilder = new StringBuilder();
        promptBuilder.append(promptRegistry.wrapUntrustedBlock("topic_context", topicContext.toString())).append("\n\n");
        if (StringUtils.hasText(studentContext)) {
            promptBuilder.append(promptRegistry.wrapUntrustedBlock("student_context", studentContext)).append("\n\n");
        }
        if (ragCtx.hasSources()) {
            promptBuilder.append(promptRegistry.wrapUntrustedBlock("rag_sources", ragCtx.formattedSourcesBlock())).append("\n\n");
        }
        promptBuilder.append(promptRegistry.wrapUntrustedBlock("request_parameters", paramsBlock));

        AiExecutionService.AiExecutionResult<GeneratedQuestionsAiPayload> res =
                aiExecutionService.executeStructured(
                        userId,
                        "QUESTION_GENERATOR",
                        promptBuilder.toString(),
                        GeminiResponseSchemas.questionGeneratorSchema(),
                        GeneratedQuestionsAiPayload.class
                );

        List<RagCitationDto> verifiedCitations = ragRetrievalService.filterVerifiedCitations(
                res.payload().citedSourceIds(),
                ragCtx
        );

        List<GeneratedQuestionsDto.GeneratedQuestionDto> questionDtos = res.payload().questions().stream()
                .map(q -> new GeneratedQuestionsDto.GeneratedQuestionDto(
                        UUID.randomUUID().toString(),
                        q.type(),
                        q.prompt(),
                        q.options(),
                        q.correctAnswer(),
                        q.explanation(),
                        q.hints()
                ))
                .toList();

        AiSession saved = transactionTemplate.execute(status -> {
            AiSession session = new AiSession();
            session.setUserId(userId);
            session.setSessionType(AiSession.TYPE_QUESTION_GENERATOR);
            session.setDomain(domain);
            session.setTopic(topic);
            session.setTitle("Practice (" + req.questionType() + "): " + topic.getTitle());
            session.setStatus(AiSession.STATUS_COMPLETED);
            session = sessionRepository.saveAndFlush(session);

            AiMessage msg = new AiMessage();
            msg.setSession(session);
            msg.setRole(AiMessage.ROLE_ASSISTANT);
            msg.setContent("Generated " + questionDtos.size() + " " + req.questionType() + " question(s) on " + topic.getTitle());
            msg.setStructuredPayload(mapper.writeJson(res.payload()));
            msg.setCitationsJson(mapper.writeJson(verifiedCitations));
            msg.setSequenceNumber(1);
            messageRepository.saveAndFlush(msg);
            return session;
        });

        return new GeneratedQuestionsDto(
                saved != null ? saved.getId() : null,
                topic.getId(),
                topic.getTitle(),
                req.difficulty(),
                questionDtos,
                verifiedCitations
        );
    }
}
