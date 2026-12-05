package com.placementcopilot.ai.service;

import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.dto.AiEvaluationDto;
import com.placementcopilot.ai.dto.InterviewTurnHistoryItem;
import com.placementcopilot.ai.dto.MockInterviewQuestionAiPayload;
import com.placementcopilot.ai.dto.MockInterviewSessionDto;
import com.placementcopilot.ai.dto.MockInterviewTurnDto;
import com.placementcopilot.ai.dto.StartMockInterviewRequest;
import com.placementcopilot.ai.dto.SubmitInterviewAnswerRequest;
import com.placementcopilot.ai.entity.AiEvaluation;
import com.placementcopilot.ai.entity.AiMessage;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.ai.repository.AiMessageRepository;
import com.placementcopilot.ai.repository.AiSessionRepository;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class MockInterviewService {

    private final AiSessionRepository sessionRepository;
    private final AiMessageRepository messageRepository;
    private final AiEvaluationRepository evaluationRepository;
    private final DomainCatalogService domainCatalogService;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final AnswerEvaluationService answerEvaluationService;
    private final StudentAiContextService studentAiContextService;
    private final AiDtoMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public MockInterviewService(
            AiSessionRepository sessionRepository,
            AiMessageRepository messageRepository,
            AiEvaluationRepository evaluationRepository,
            DomainCatalogService domainCatalogService,
            PromptTemplateRegistry promptRegistry,
            AiExecutionService aiExecutionService,
            AnswerEvaluationService answerEvaluationService,
            StudentAiContextService studentAiContextService,
            AiDtoMapper mapper,
            TransactionTemplate transactionTemplate
    ) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.evaluationRepository = evaluationRepository;
        this.domainCatalogService = domainCatalogService;
        this.promptRegistry = promptRegistry;
        this.aiExecutionService = aiExecutionService;
        this.answerEvaluationService = answerEvaluationService;
        this.studentAiContextService = studentAiContextService;
        this.mapper = mapper;
        this.transactionTemplate = transactionTemplate;
    }

    public MockInterviewSessionDto startInterview(UUID userId, StartMockInterviewRequest req) {
        Domain domain = domainCatalogService.getActiveDomainOrThrow(req.domainId());
        Topic topic = req.topicId() != null
                ? domainCatalogService.getActiveTopicOrThrow(req.topicId())
                : null;

        String targetRole = StringUtils.hasText(req.targetRole())
                ? req.targetRole().trim()
                : domain.getName() + " Engineer";
        int totalQuestions = req.questionCount();

        StringBuilder ctx = new StringBuilder();
        ctx.append("Domain: ").append(domain.getName()).append("\n");
        if (topic != null) {
            ctx.append("Topic: ").append(topic.getTitle()).append("\n");
            if (StringUtils.hasText(topic.getDescription())) {
                ctx.append("Topic Scope: ").append(topic.getDescription()).append("\n");
            }
        }
        ctx.append("Target Role: ").append(targetRole).append("\n");
        ctx.append("Difficulty: ").append(req.difficulty()).append("\n");
        ctx.append("Question Number: 1 of ").append(totalQuestions).append("\n");

        String previousContext = formatPreviousTurns(req.previousTurns());
        String studentContext = studentAiContextService.buildStudentContextBlock(
                userId,
                topic != null ? topic.getId() : null,
                true,
                false
        );
        String userPrompt = promptRegistry.wrapUntrustedBlock("interview_context", ctx.toString())
                + (StringUtils.hasText(studentContext)
                        ? "\n\n" + promptRegistry.wrapUntrustedBlock("student_context", studentContext)
                        : "")
                + (StringUtils.hasText(previousContext)
                        ? "\n\n" + promptRegistry.wrapUntrustedBlock("previous_turns", previousContext)
                        : "")
                + "\nGenerate the opening interview question.";

        AiExecutionService.AiExecutionResult<MockInterviewQuestionAiPayload> res =
                aiExecutionService.executeStructured(
                        userId,
                        "MOCK_INTERVIEW",
                        userPrompt,
                        GeminiResponseSchemas.mockInterviewQuestionSchema(),
                        MockInterviewQuestionAiPayload.class
                );
        MockInterviewQuestionAiPayload payload = res.payload();

        AiSession savedSession = transactionTemplate.execute(status -> {
            AiSession session = new AiSession();
            session.setUserId(userId);
            session.setSessionType(AiSession.TYPE_MOCK_INTERVIEW);
            session.setDomain(domain);
            session.setTopic(topic);
            String title = topic != null
                    ? "Mock Interview: " + topic.getTitle()
                    : "Mock Interview: " + domain.getName();
            session.setTitle(title);
            session.setStatus(AiSession.STATUS_ACTIVE);
            session.setMetadataJson(mapper.writeJson(Map.of(
                    "difficulty", req.difficulty(),
                    "targetRole", targetRole,
                    "totalQuestions", totalQuestions
            )));
            session = sessionRepository.saveAndFlush(session);

            AiMessage q1 = new AiMessage();
            q1.setSession(session);
            q1.setRole(AiMessage.ROLE_ASSISTANT);
            q1.setContent(payload.question());
            q1.setStructuredPayload(mapper.writeJson(payload));
            q1.setSequenceNumber(1);
            messageRepository.saveAndFlush(q1);

            return sessionRepository.findByIdAndUserIdWithRelations(session.getId(), userId).orElse(session);
        });

        return new MockInterviewSessionDto(
                mapper.toSessionSummary(savedSession),
                req.difficulty(),
                targetRole,
                totalQuestions,
                1,
                payload.question(),
                payload.expectedFocusAreas(),
                payload.hintsAvailable()
        );
    }

    public MockInterviewTurnDto submitAnswer(UUID userId, UUID sessionId, SubmitInterviewAnswerRequest req) {
        InterviewState state = transactionTemplate.execute(status -> loadActiveState(userId, sessionId, req));
        if (state == null) {
            throw new ResourceNotFoundException("Mock interview session not found");
        }

        String mergedHistory = mergeHistoryWithPreviousTurns(state.historyText(), req.previousTurns());
        AiEvaluationDto evaluation = answerEvaluationService.evaluateInterviewTurn(
                userId,
                state.sessionRef(),
                state.topicRef(),
                state.difficulty(),
                state.questionText(),
                req.userAnswer().trim(),
                mergedHistory
        );

        int answeredCount = state.previousEvaluationsCount() + 1;
        boolean sessionCompleted = answeredCount >= state.totalQuestions();

        MockInterviewQuestionAiPayload nextQuestionPayload = null;
        if (!sessionCompleted) {
            String nextPrompt = buildNextQuestionPrompt(
                    state,
                    mergedHistory,
                    req.userAnswer().trim(),
                    evaluation,
                    answeredCount + 1
            );
            nextQuestionPayload = aiExecutionService.executeStructured(
                    userId,
                    "MOCK_INTERVIEW",
                    nextPrompt,
                    GeminiResponseSchemas.mockInterviewQuestionSchema(),
                    MockInterviewQuestionAiPayload.class
            ).payload();
        }

        final MockInterviewQuestionAiPayload finalNext = nextQuestionPayload;
        MockInterviewTurnDto.InterviewSummaryReport summaryReport = transactionTemplate.execute(status -> {
            AiSession session = sessionRepository.findByIdAndUserIdWithRelations(sessionId, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Mock interview session not found"));
            int nextSeq = messageRepository.findMaxSequenceNumber(sessionId) + 1;

            AiMessage answerMsg = new AiMessage();
            answerMsg.setSession(session);
            answerMsg.setRole(AiMessage.ROLE_USER);
            answerMsg.setContent(req.userAnswer().trim());
            answerMsg.setSequenceNumber(nextSeq);
            messageRepository.save(answerMsg);

            if (sessionCompleted) {
                session.setStatus(AiSession.STATUS_COMPLETED);
                List<AiEvaluation> allEvals = evaluationRepository
                        .findBySessionIdAndUserIdOrderByCreatedAtAsc(sessionId, userId);
                MockInterviewTurnDto.InterviewSummaryReport report = buildFinalScorecard(allEvals, evaluation);

                AiMessage summaryMsg = new AiMessage();
                summaryMsg.setSession(session);
                summaryMsg.setRole(AiMessage.ROLE_ASSISTANT);
                summaryMsg.setContent(report.summaryMessage());
                summaryMsg.setSequenceNumber(nextSeq + 1);
                messageRepository.save(summaryMsg);
                sessionRepository.saveAndFlush(session);

                return report;
            } else {
                AiMessage nextQMsg = new AiMessage();
                nextQMsg.setSession(session);
                nextQMsg.setRole(AiMessage.ROLE_ASSISTANT);
                nextQMsg.setContent(finalNext.question());
                nextQMsg.setStructuredPayload(mapper.writeJson(finalNext));
                nextQMsg.setSequenceNumber(nextSeq + 1);
                messageRepository.save(nextQMsg);
                sessionRepository.saveAndFlush(session);
                return null;
            }
        });

        return new MockInterviewTurnDto(
                sessionId,
                evaluation,
                finalNext != null ? finalNext.question() : null,
                finalNext != null ? finalNext.expectedFocusAreas() : List.of(),
                finalNext != null ? finalNext.hintsAvailable() : List.of(),
                sessionCompleted ? state.totalQuestions() : answeredCount + 1,
                state.totalQuestions(),
                sessionCompleted,
                summaryReport
        );
    }

    private InterviewState loadActiveState(UUID userId, UUID sessionId, SubmitInterviewAnswerRequest req) {
        AiSession session = sessionRepository.findByIdAndUserIdWithRelations(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Mock interview session not found"));
        if (!AiSession.TYPE_MOCK_INTERVIEW.equals(session.getSessionType())) {
            throw new BadRequestException("INVALID_SESSION_TYPE", "Session is not a Mock Interview session");
        }
        if (!AiSession.STATUS_ACTIVE.equals(session.getStatus())) {
            throw new ConflictException("INTERVIEW_ALREADY_COMPLETED", "This mock interview session is already completed");
        }

        Map<String, Object> meta = mapper.readMap(session.getMetadataJson());
        String difficulty = String.valueOf(meta.getOrDefault("difficulty", "INTERMEDIATE"));
        String targetRole = String.valueOf(meta.getOrDefault("targetRole", "Software Engineer"));
        int totalQuestions = meta.get("totalQuestions") instanceof Number n ? n.intValue() : 3;

        String activeQuestion = StringUtils.hasText(req.questionText())
                ? req.questionText().trim()
                : messageRepository.findFirstBySessionIdAndRoleOrderBySequenceNumberDesc(sessionId, AiMessage.ROLE_ASSISTANT)
                        .map(AiMessage::getContent)
                        .orElseThrow(() -> new BadRequestException("MISSING_QUESTION", "No active interview question found"));

        List<AiMessage> recentDesc = new ArrayList<>(messageRepository.findTop12BySessionIdOrderBySequenceNumberDesc(sessionId));
        Collections.reverse(recentDesc);
        String historyText = recentDesc.stream()
                .map(m -> m.getRole() + ": " + m.getContent())
                .collect(Collectors.joining("\n"));

        int previousEvaluations = evaluationRepository.findBySessionIdAndUserIdOrderByCreatedAtAsc(sessionId, userId).size();

        return new InterviewState(
                session,
                session.getDomain(),
                session.getTopic(),
                difficulty,
                targetRole,
                totalQuestions,
                activeQuestion,
                historyText,
                previousEvaluations
        );
    }

    private String buildNextQuestionPrompt(
            InterviewState state,
            String conversationHistory,
            String lastAnswer,
            AiEvaluationDto evaluation,
            int nextQuestionNumber
    ) {
        StringBuilder ctx = new StringBuilder();
        if (state.domainRef() != null) {
            ctx.append("Domain: ").append(state.domainRef().getName()).append("\n");
        }
        if (state.topicRef() != null) {
            ctx.append("Topic: ").append(state.topicRef().getTitle()).append("\n");
        }
        ctx.append("Target Role: ").append(state.targetRole()).append("\n");
        ctx.append("Difficulty: ").append(state.difficulty()).append("\n");
        ctx.append("Next Question Number: ").append(nextQuestionNumber).append(" of ").append(state.totalQuestions()).append("\n");
        ctx.append("Previous Answer Score: ").append(evaluation.overallScore()).append("/100\n");
        if (!evaluation.gaps().isEmpty()) {
            ctx.append("Identified Gaps: ").append(String.join("; ", evaluation.gaps())).append("\n");
        }

        String studentContext = studentAiContextService.buildStudentContextBlock(
                state.sessionRef().getUserId(),
                state.topicRef() != null ? state.topicRef().getId() : null,
                true,
                false
        );

        return promptRegistry.wrapUntrustedBlock("interview_context", ctx.toString()) + "\n\n"
                + (StringUtils.hasText(studentContext)
                        ? promptRegistry.wrapUntrustedBlock("student_context", studentContext) + "\n\n"
                        : "")
                + promptRegistry.wrapUntrustedBlock("conversation_history", conversationHistory) + "\n\n"
                + promptRegistry.wrapUntrustedBlock("student_answer", lastAnswer) + "\n"
                + "Generate the next context-aware follow-up interview question.";
    }

    private String formatPreviousTurns(List<InterviewTurnHistoryItem> previousTurns) {
        if (previousTurns == null || previousTurns.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < previousTurns.size(); i++) {
            InterviewTurnHistoryItem turn = previousTurns.get(i);
            if (turn == null) continue;
            if (StringUtils.hasText(turn.question())) {
                sb.append("Turn ").append(i + 1).append(" Q: ").append(turn.question().trim()).append("\n");
            }
            if (StringUtils.hasText(turn.answer())) {
                sb.append("Turn ").append(i + 1).append(" A: ").append(turn.answer().trim()).append("\n");
            }
        }
        return sb.toString().trim();
    }

    private String mergeHistoryWithPreviousTurns(String dbHistory, List<InterviewTurnHistoryItem> clientTurns) {
        String clientFormatted = formatPreviousTurns(clientTurns);
        if (!StringUtils.hasText(clientFormatted)) {
            return dbHistory;
        }
        if (!StringUtils.hasText(dbHistory)) {
            return clientFormatted;
        }
        return clientFormatted + "\n\n" + dbHistory;
    }

    private MockInterviewTurnDto.InterviewSummaryReport buildFinalScorecard(
            List<AiEvaluation> allEvals,
            AiEvaluationDto latestEval
    ) {
        List<AiEvaluationDto> dtos = allEvals.isEmpty()
                ? List.of(latestEval)
                : allEvals.stream().map(mapper::toEvaluationDto).toList();

        BigDecimal avgScore = dtos.stream()
                .map(AiEvaluationDto::overallScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(dtos.size()), 2, RoundingMode.HALF_UP);

        int depthScore = clampScore(Math.round(dtos.stream()
                .mapToInt(d -> d.rubricScores().depth() * 4)
                .average()
                .orElse(0)));
        int clarityScore = clampScore(Math.round(dtos.stream()
                .mapToInt(d -> d.rubricScores().clarity() * 4)
                .average()
                .orElse(0)));
        int edgeCaseScore = clampScore(Math.round(dtos.stream()
                .mapToInt(d -> (d.rubricScores().accuracy() + d.rubricScores().completeness()) * 2)
                .average()
                .orElse(0)));

        List<String> improvements = dtos.stream()
                .flatMap(d -> d.gaps().stream())
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .limit(6)
                .toList();

        String summaryText = "Mock interview completed across " + dtos.size()
                + " question(s) with average score " + avgScore + "/100.";
        return new MockInterviewTurnDto.InterviewSummaryReport(
                avgScore,
                dtos.size(),
                summaryText,
                depthScore,
                clarityScore,
                edgeCaseScore,
                improvements
        );
    }

    private int clampScore(long raw) {
        return (int) Math.max(0L, Math.min(100L, raw));
    }

    private record InterviewState(
            AiSession sessionRef,
            Domain domainRef,
            Topic topicRef,
            String difficulty,
            String targetRole,
            int totalQuestions,
            String questionText,
            String historyText,
            int previousEvaluationsCount
    ) {
    }
}
