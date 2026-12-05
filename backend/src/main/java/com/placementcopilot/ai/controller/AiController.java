package com.placementcopilot.ai.controller;

import com.placementcopilot.ai.dto.AiEvaluationDto;
import com.placementcopilot.ai.dto.AiMentorBriefingDto;
import com.placementcopilot.ai.dto.AiQuotaStatusDto;
import com.placementcopilot.ai.dto.AiSessionDetailDto;
import com.placementcopilot.ai.dto.AiSessionSummaryDto;
import com.placementcopilot.ai.dto.CreateStudySessionRequest;
import com.placementcopilot.ai.dto.EvaluateAnswerRequest;
import com.placementcopilot.ai.dto.GenerateQuestionsRequest;
import com.placementcopilot.ai.dto.GenerateTopicBlueprintRequest;
import com.placementcopilot.ai.dto.GeneratedQuestionsDto;
import com.placementcopilot.ai.dto.MentorBriefingRequest;
import com.placementcopilot.ai.dto.MockInterviewSessionDto;
import com.placementcopilot.ai.dto.MockInterviewTurnDto;
import com.placementcopilot.ai.dto.SendStudyMessageRequest;
import com.placementcopilot.ai.dto.StartMockInterviewRequest;
import com.placementcopilot.ai.dto.StudyAssistantReplyDto;
import com.placementcopilot.ai.dto.SubmitInterviewAnswerRequest;
import com.placementcopilot.ai.dto.TopicStudyBlueprintDto;
import com.placementcopilot.ai.dto.UpdateTopicBlueprintNotesRequest;
import com.placementcopilot.ai.service.AiConfigService;
import com.placementcopilot.ai.service.AiMentorService;
import com.placementcopilot.ai.service.AiSessionQueryService;
import com.placementcopilot.ai.service.AnswerEvaluationService;
import com.placementcopilot.ai.service.MockInterviewService;
import com.placementcopilot.ai.service.QuestionGeneratorService;
import com.placementcopilot.ai.service.StudyAssistantService;
import com.placementcopilot.ai.service.TopicBlueprintService;
import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai")
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
@Tag(name = "AI Hub", description = "Gemini Study Assistant, Mock Interview, Answer Evaluation, Practice Generator & Mentor")
public class AiController {

    private final AiSessionQueryService sessionQueryService;
    private final StudyAssistantService studyAssistantService;
    private final MockInterviewService mockInterviewService;
    private final AnswerEvaluationService answerEvaluationService;
    private final QuestionGeneratorService questionGeneratorService;
    private final AiMentorService mentorService;
    private final AiConfigService aiConfigService;
    private final TopicBlueprintService topicBlueprintService;

    public AiController(
            AiSessionQueryService sessionQueryService,
            StudyAssistantService studyAssistantService,
            MockInterviewService mockInterviewService,
            AnswerEvaluationService answerEvaluationService,
            QuestionGeneratorService questionGeneratorService,
            AiMentorService mentorService,
            AiConfigService aiConfigService,
            TopicBlueprintService topicBlueprintService
    ) {
        this.sessionQueryService = sessionQueryService;
        this.studyAssistantService = studyAssistantService;
        this.mockInterviewService = mockInterviewService;
        this.answerEvaluationService = answerEvaluationService;
        this.questionGeneratorService = questionGeneratorService;
        this.mentorService = mentorService;
        this.aiConfigService = aiConfigService;
        this.topicBlueprintService = topicBlueprintService;
    }

    @GetMapping("/sessions")
    @Operation(summary = "List AI sessions owned by current user")
    public ResponseEntity<PageResponse<AiSessionSummaryDto>> listSessions(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                sessionQueryService.listSessions(SecurityUtils.getCurrentUserId(), type, page, size)
        );
    }

    @GetMapping("/sessions/{sessionId}")
    @Operation(summary = "Get AI session transcript and evaluations")
    public ResponseEntity<AiSessionDetailDto> getSessionDetail(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(
                sessionQueryService.getSessionDetail(SecurityUtils.getCurrentUserId(), sessionId)
        );
    }

    @GetMapping("/evaluations")
    @Operation(summary = "List structured AI evaluations for current user")
    public ResponseEntity<PageResponse<AiEvaluationDto>> listEvaluations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                sessionQueryService.listEvaluations(SecurityUtils.getCurrentUserId(), page, size)
        );
    }

    @GetMapping("/quota")
    @Operation(summary = "Get per-feature AI quota status for current user")
    public ResponseEntity<List<AiQuotaStatusDto>> getQuotaStatus() {
        return ResponseEntity.ok(
                aiConfigService.getQuotaStatuses(SecurityUtils.getCurrentUserId())
        );
    }

    @PostMapping("/study-assistant/sessions")
    @Operation(summary = "Create a Study Assistant conversation session")
    public ResponseEntity<AiSessionSummaryDto> createStudySession(
            @Valid @RequestBody(required = false) CreateStudySessionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(studyAssistantService.createSession(SecurityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/study-assistant/sessions/{sessionId}/messages")
    @Operation(summary = "Send a study question and receive structured Gemini tutoring response")
    public ResponseEntity<StudyAssistantReplyDto> sendStudyMessage(
            @PathVariable UUID sessionId,
            @Valid @RequestBody SendStudyMessageRequest request
    ) {
        return ResponseEntity.ok(
                studyAssistantService.sendMessage(SecurityUtils.getCurrentUserId(), sessionId, request)
        );
    }

    @PostMapping("/mock-interviews")
    @Operation(summary = "Start an adaptive mock interview session")
    public ResponseEntity<MockInterviewSessionDto> startMockInterview(
            @Valid @RequestBody StartMockInterviewRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mockInterviewService.startInterview(SecurityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/mock-interviews/{sessionId}/answer")
    @Operation(summary = "Submit an answer for rubric evaluation and next adaptive question")
    public ResponseEntity<MockInterviewTurnDto> submitInterviewAnswer(
            @PathVariable UUID sessionId,
            @Valid @RequestBody SubmitInterviewAnswerRequest request
    ) {
        return ResponseEntity.ok(
                mockInterviewService.submitAnswer(SecurityUtils.getCurrentUserId(), sessionId, request)
        );
    }

    @PostMapping("/evaluate-answer")
    @Operation(summary = "Evaluate a technical answer against structured interview rubrics")
    public ResponseEntity<AiEvaluationDto> evaluateAnswer(
            @Valid @RequestBody EvaluateAnswerRequest request
    ) {
        return ResponseEntity.ok(
                answerEvaluationService.evaluateStandalone(SecurityUtils.getCurrentUserId(), request)
        );
    }

    @PostMapping("/questions/generate")
    @Operation(summary = "Generate structured placement practice questions for a syllabus topic")
    public ResponseEntity<GeneratedQuestionsDto> generateQuestions(
            @Valid @RequestBody GenerateQuestionsRequest request
    ) {
        return ResponseEntity.ok(
                questionGeneratorService.generateQuestions(SecurityUtils.getCurrentUserId(), request)
        );
    }

    @PostMapping("/mentor/briefing")
    @Operation(summary = "Generate a personalized AI Mentor briefing from real readiness and streak data")
    public ResponseEntity<AiMentorBriefingDto> generateMentorBriefing(
            @Valid @RequestBody(required = false) MentorBriefingRequest request
    ) {
        return ResponseEntity.ok(
                mentorService.generateBriefing(SecurityUtils.getCurrentUserId(), request)
        );
    }

    @GetMapping("/roadmap/topics/{topicId}/study-blueprint")
    @Operation(summary = "Load saved AI + RAG study blueprint and personal revision notes for current user")
    public ResponseEntity<TopicStudyBlueprintDto> getSavedTopicStudyBlueprint(
            @PathVariable UUID topicId
    ) {
        return topicBlueprintService.getSavedBlueprint(SecurityUtils.getCurrentUserId(), topicId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/roadmap/topics/{topicId}/study-blueprint")
    @Operation(summary = "Generate a grounded AI + RAG study blueprint for a roadmap topic")
    public ResponseEntity<TopicStudyBlueprintDto> generateTopicStudyBlueprint(
            @PathVariable UUID topicId,
            @Valid @RequestBody(required = false) GenerateTopicBlueprintRequest request
    ) {
        return ResponseEntity.ok(
                topicBlueprintService.generateBlueprint(SecurityUtils.getCurrentUserId(), topicId, request)
        );
    }

    @PutMapping("/roadmap/topics/{topicId}/study-blueprint/notes")
    @Operation(summary = "Save personal revision notes on a topic study blueprint")
    public ResponseEntity<TopicStudyBlueprintDto> updateTopicBlueprintNotes(
            @PathVariable UUID topicId,
            @Valid @RequestBody UpdateTopicBlueprintNotesRequest request
    ) {
        return ResponseEntity.ok(
                topicBlueprintService.updateNotes(SecurityUtils.getCurrentUserId(), topicId, request)
        );
    }
}
