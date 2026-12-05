package com.placementcopilot.ai.dto;

import com.placementcopilot.ai.rag.dto.RagCitationDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TopicStudyBlueprintDto(
        UUID topicId,
        String topicTitle,
        String overviewAndWhyItMatters,
        List<BlueprintStepDto> stepByStepPlan,
        List<String> mustKnowConcepts,
        String practiceAndMiniProject,
        List<BlueprintInterviewQuestionDto> topInterviewQuestions,
        List<String> citedSourceIds,
        List<RagCitationDto> verifiedCitations,
        String modelUsed,
        String userNotes,
        Instant generatedAt,
        Instant updatedAt
) {
    public record BlueprintStepDto(
            String phaseLabel,
            List<String> focusSubtopics,
            List<String> actionableTasks,
            String estimatedDuration
    ) {
    }

    public record BlueprintInterviewQuestionDto(
            String question,
            String answerHint
    ) {
    }
}
