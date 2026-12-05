package com.placementcopilot.ai.dto;

import java.util.List;

public record TopicBlueprintAiPayload(
        String overviewAndWhyItMatters,
        List<BlueprintStepPayload> stepByStepPlan,
        List<String> mustKnowConcepts,
        String practiceAndMiniProject,
        List<InterviewQuestionPayload> topInterviewQuestions,
        List<String> citedSourceIds
) {
    public record BlueprintStepPayload(
            String phaseLabel,
            List<String> focusSubtopics,
            List<String> actionableTasks,
            String estimatedDuration
    ) {
    }

    public record InterviewQuestionPayload(
            String question,
            String answerHint
    ) {
    }
}
