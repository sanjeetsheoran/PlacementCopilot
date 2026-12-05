package com.placementcopilot.ai.service;

import com.placementcopilot.ai.core.AiExecutionService;
import com.placementcopilot.ai.core.GeminiResponseSchemas;
import com.placementcopilot.ai.dto.AiEvaluationDto;
import com.placementcopilot.ai.dto.AnswerEvaluationAiPayload;
import com.placementcopilot.ai.dto.EvaluateAnswerRequest;
import com.placementcopilot.ai.entity.AiEvaluation;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class AnswerEvaluationService {

    private final AiEvaluationRepository evaluationRepository;
    private final DomainCatalogService domainCatalogService;
    private final PromptTemplateRegistry promptRegistry;
    private final AiExecutionService aiExecutionService;
    private final StudentAiContextService studentAiContextService;
    private final AiDtoMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public AnswerEvaluationService(
            AiEvaluationRepository evaluationRepository,
            DomainCatalogService domainCatalogService,
            PromptTemplateRegistry promptRegistry,
            AiExecutionService aiExecutionService,
            StudentAiContextService studentAiContextService,
            AiDtoMapper mapper,
            TransactionTemplate transactionTemplate
    ) {
        this.evaluationRepository = evaluationRepository;
        this.domainCatalogService = domainCatalogService;
        this.promptRegistry = promptRegistry;
        this.aiExecutionService = aiExecutionService;
        this.studentAiContextService = studentAiContextService;
        this.mapper = mapper;
        this.transactionTemplate = transactionTemplate;
    }

    public AiEvaluationDto evaluateStandalone(UUID userId, EvaluateAnswerRequest req) {
        Topic topic = req.topicId() != null
                ? domainCatalogService.getActiveTopicOrThrow(req.topicId())
                : null;
        String difficulty = StringUtils.hasText(req.difficulty()) ? req.difficulty() : "INTERMEDIATE";

        return performEvaluation(
                userId,
                null,
                topic,
                AiEvaluation.TYPE_PRACTICE_ANSWER,
                difficulty,
                req.questionText().trim(),
                req.userAnswer().trim(),
                null
        );
    }

    public AiEvaluationDto evaluateInterviewTurn(
            UUID userId,
            AiSession session,
            Topic topic,
            String difficulty,
            String questionText,
            String userAnswer
    ) {
        return evaluateInterviewTurn(userId, session, topic, difficulty, questionText, userAnswer, null);
    }

    public AiEvaluationDto evaluateInterviewTurn(
            UUID userId,
            AiSession session,
            Topic topic,
            String difficulty,
            String questionText,
            String userAnswer,
            String previousTurnsContext
    ) {
        return performEvaluation(
                userId,
                session,
                topic,
                AiEvaluation.TYPE_MOCK_INTERVIEW_ANSWER,
                StringUtils.hasText(difficulty) ? difficulty : "INTERMEDIATE",
                questionText,
                userAnswer,
                previousTurnsContext
        );
    }

    private AiEvaluationDto performEvaluation(
            UUID userId,
            AiSession session,
            Topic topic,
            String evaluationType,
            String difficulty,
            String questionText,
            String userAnswer,
            String previousTurnsContext
    ) {
        StringBuilder context = new StringBuilder();
        context.append("Difficulty: ").append(difficulty).append("\n");
        if (topic != null) {
            context.append("Topic: ").append(topic.getTitle()).append("\n");
            if (StringUtils.hasText(topic.getDescription())) {
                context.append("Topic Description: ").append(topic.getDescription()).append("\n");
            }
        }

        String studentContext = studentAiContextService.buildStudentContextBlock(
                userId,
                topic != null ? topic.getId() : null,
                false,
                false
        );

        StringBuilder promptBuilder = new StringBuilder();
        promptBuilder.append(promptRegistry.wrapUntrustedBlock("evaluation_context", context.toString())).append("\n\n");
        if (StringUtils.hasText(studentContext)) {
            promptBuilder.append(promptRegistry.wrapUntrustedBlock("student_context", studentContext)).append("\n\n");
        }
        if (StringUtils.hasText(previousTurnsContext)) {
            promptBuilder.append(promptRegistry.wrapUntrustedBlock("previous_turns", previousTurnsContext)).append("\n\n");
        }
        promptBuilder.append(promptRegistry.wrapUntrustedBlock("question_text", questionText)).append("\n\n")
                .append(promptRegistry.wrapUntrustedBlock("student_answer", userAnswer));
        String userPrompt = promptBuilder.toString();

        AiExecutionService.AiExecutionResult<AnswerEvaluationAiPayload> result = aiExecutionService.executeStructured(
                userId,
                "ANSWER_EVALUATION",
                userPrompt,
                GeminiResponseSchemas.answerEvaluationSchema(),
                AnswerEvaluationAiPayload.class
        );
        AnswerEvaluationAiPayload payload = result.payload();

        AiEvaluation saved = transactionTemplate.execute(status -> {
            AiEvaluation eval = new AiEvaluation();
            eval.setUserId(userId);
            eval.setSession(session);
            eval.setTopic(topic);
            eval.setEvaluationType(evaluationType);
            eval.setQuestionText(questionText);
            eval.setUserAnswer(userAnswer);
            eval.setOverallScore(BigDecimal.valueOf(payload.overallScore()).setScale(2, RoundingMode.HALF_UP));
            eval.setRubricScoresJson(mapper.writeJson(payload.rubricScores()));
            eval.setFeedbackJson(mapper.writeJson(new AiDtoMapper.EvaluationFeedbackJson(
                    payload.strengths(),
                    payload.gaps(),
                    payload.idealAnswerOutline(),
                    payload.followUpQuestion()
            )));
            eval.setModelUsed(result.modelUsed());
            return evaluationRepository.saveAndFlush(eval);
        });

        return mapper.toEvaluationDto(saved);
    }
}
