package com.placementcopilot.ai.service;

import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.dto.AiSessionSummaryDto;
import com.placementcopilot.ai.dto.CreateStudySessionRequest;
import com.placementcopilot.ai.dto.SendStudyMessageRequest;
import com.placementcopilot.ai.dto.StudyAssistantAiPayload;
import com.placementcopilot.ai.dto.StudyAssistantReplyDto;
import com.placementcopilot.ai.entity.AiMessage;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.rag.dto.RagCitationDto;
import com.placementcopilot.ai.rag.service.RagRetrievalService;
import com.placementcopilot.ai.repository.AiMessageRepository;
import com.placementcopilot.ai.repository.AiSessionRepository;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class StudyAssistantService {

    private final AiSessionRepository sessionRepository;
    private final AiMessageRepository messageRepository;
    private final DomainCatalogService domainCatalogService;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final RagRetrievalService ragRetrievalService;
    private final StudentAiContextService studentAiContextService;
    private final AiDtoMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public StudyAssistantService(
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

    @Transactional
    public AiSessionSummaryDto createSession(UUID userId, CreateStudySessionRequest req) {
        Domain domain = req != null && req.domainId() != null
                ? domainCatalogService.getActiveDomainOrThrow(req.domainId())
                : null;
        Topic topic = req != null && req.topicId() != null
                ? domainCatalogService.getActiveTopicOrThrow(req.topicId())
                : null;

        String defaultTitle = topic != null
                ? "Study: " + topic.getTitle()
                : domain != null
                        ? "Study: " + domain.getName()
                        : "Placement Study Assistant";
        String title = req != null && StringUtils.hasText(req.title())
                ? req.title().trim()
                : defaultTitle;

        AiSession session = new AiSession();
        session.setUserId(userId);
        session.setSessionType(AiSession.TYPE_STUDY_ASSISTANT);
        session.setDomain(domain);
        session.setTopic(topic);
        session.setTitle(title);
        session.setStatus(AiSession.STATUS_ACTIVE);
        session = sessionRepository.saveAndFlush(session);

        AiSession reloaded = sessionRepository.findByIdAndUserIdWithRelations(session.getId(), userId).orElse(session);
        return mapper.toSessionSummary(reloaded);
    }

    public StudyAssistantReplyDto sendMessage(UUID userId, UUID sessionId, SendStudyMessageRequest req) {
        StudyContext ctx = transactionTemplate.execute(status -> loadContext(userId, sessionId));
        if (ctx == null) {
            throw new ResourceNotFoundException("AI session not found");
        }

        boolean useRag = !Boolean.FALSE.equals(req.includeRagContext());
        String enrichedRagQuery = studentAiContextService.buildEnrichedRagQuery(userId, ctx.topicId(), req.message());
        RagRetrievalService.RagRetrievalContext ragCtx = useRag
                ? ragRetrievalService.retrieveForQuery(userId, enrichedRagQuery, ctx.domainId(), ctx.topicId())
                : RagRetrievalService.RagRetrievalContext.empty();
        String studentContext = studentAiContextService.buildStudentContextBlock(userId, ctx.topicId(), false, false);

        String userPrompt = buildPrompt(ctx, ragCtx, studentContext, req.message());
        AiExecutionService.AiExecutionResult<StudyAssistantAiPayload> result = aiExecutionService.executeStructured(
                userId,
                "STUDY_ASSISTANT",
                userPrompt,
                GeminiResponseSchemas.studyAssistantSchema(),
                StudyAssistantAiPayload.class
        );
        StudyAssistantAiPayload payload = result.payload();

        List<RagCitationDto> verifiedCitations = ragRetrievalService.filterVerifiedCitations(
                payload.citedSourceIds(),
                ragCtx
        );
        List<String> verifiedIds = verifiedCitations.stream().map(RagCitationDto::sourceId).toList();

        AiMessage assistantMsg = transactionTemplate.execute(status -> {
            AiSession session = sessionRepository.findByIdAndUserIdWithRelations(sessionId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("AI session not found"));
            int nextSeq = messageRepository.findMaxSequenceNumber(sessionId) + 1;

            AiMessage userMsg = new AiMessage();
            userMsg.setSession(session);
            userMsg.setRole(AiMessage.ROLE_USER);
            userMsg.setContent(req.message().trim());
            userMsg.setSequenceNumber(nextSeq);
            messageRepository.save(userMsg);

            AiMessage aiMsg = new AiMessage();
            aiMsg.setSession(session);
            aiMsg.setRole(AiMessage.ROLE_ASSISTANT);
            aiMsg.setContent(payload.answer());
            aiMsg.setStructuredPayload(mapper.writeJson(payload));
            aiMsg.setCitationsJson(mapper.writeJson(verifiedCitations));
            aiMsg.setSequenceNumber(nextSeq + 1);
            aiMsg = messageRepository.saveAndFlush(aiMsg);

            sessionRepository.save(session);
            return aiMsg;
        });

        return new StudyAssistantReplyDto(
                sessionId,
                assistantMsg != null ? assistantMsg.getId() : null,
                payload.answer(),
                payload.keyConcepts(),
                payload.followUpSuggestions(),
                payload.practicePrompt(),
                verifiedIds,
                verifiedCitations,
                assistantMsg != null ? assistantMsg.getCreatedAt() : null
        );
    }

    private StudyContext loadContext(UUID userId, UUID sessionId) {
        AiSession session = sessionRepository.findByIdAndUserIdWithRelations(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("AI session not found"));
        if (!AiSession.TYPE_STUDY_ASSISTANT.equals(session.getSessionType())) {
            throw new BadRequestException("INVALID_SESSION_TYPE", "Session is not a Study Assistant session");
        }

        StringBuilder topicContext = new StringBuilder();
        if (session.getDomain() != null) {
            topicContext.append("Domain: ").append(session.getDomain().getName()).append("\n");
        }
        if (session.getTopic() != null) {
            Topic t = session.getTopic();
            topicContext.append("Topic: ").append(t.getTitle()).append(" (Difficulty: ")
                    .append(t.getDifficulty()).append(")\n");
            if (StringUtils.hasText(t.getDescription())) {
                topicContext.append("Description: ").append(t.getDescription()).append("\n");
            }
            List<Subtopic> subtopics = domainCatalogService.getActiveSubtopicsForTopic(t.getId());
            if (!subtopics.isEmpty()) {
                topicContext.append("Subtopics: ")
                        .append(subtopics.stream().map(Subtopic::getTitle).collect(Collectors.joining(", ")))
                        .append("\n");
            }
        }

        List<AiMessage> recentDesc = new ArrayList<>(messageRepository.findTop12BySessionIdOrderBySequenceNumberDesc(sessionId));
        Collections.reverse(recentDesc);
        String historyText = recentDesc.stream()
                .map(m -> m.getRole() + ": " + m.getContent())
                .collect(Collectors.joining("\n"));

        UUID domainId = session.getDomain() != null ? session.getDomain().getId() : null;
        UUID topicId = session.getTopic() != null ? session.getTopic().getId() : null;
        return new StudyContext(domainId, topicId, topicContext.toString(), historyText);
    }

    private String buildPrompt(
            StudyContext ctx,
            RagRetrievalService.RagRetrievalContext ragCtx,
            String studentContext,
            String rawMessage
    ) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(ctx.topicContext())) {
            sb.append(promptRegistry.wrapUntrustedBlock("topic_context", ctx.topicContext())).append("\n\n");
        }
        if (StringUtils.hasText(studentContext)) {
            sb.append(promptRegistry.wrapUntrustedBlock("student_context", studentContext)).append("\n\n");
        }
        if (ragCtx != null && ragCtx.hasSources()) {
            sb.append(promptRegistry.wrapUntrustedBlock("rag_sources", ragCtx.formattedSourcesBlock())).append("\n\n");
        }
        if (StringUtils.hasText(ctx.historyText())) {
            sb.append(promptRegistry.wrapUntrustedBlock("conversation_history", ctx.historyText())).append("\n\n");
        }
        sb.append(promptRegistry.wrapUntrustedBlock("user_message", rawMessage));
        return sb.toString();
    }

    private record StudyContext(UUID domainId, UUID topicId, String topicContext, String historyText) {
    }
}
