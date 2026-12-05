package com.placementcopilot.ai.core;

import java.util.List;
import java.util.Map;

public final class GeminiResponseSchemas {

    private GeminiResponseSchemas() {
    }

    public static Map<String, Object> studyAssistantSchema() {
        return objectSchema(
                Map.of(
                        "answer", stringSchema(),
                        "keyConcepts", stringArraySchema(),
                        "followUpSuggestions", stringArraySchema(),
                        "practicePrompt", stringSchema(),
                        "citedSourceIds", stringArraySchema()
                ),
                List.of("answer", "keyConcepts", "followUpSuggestions", "practicePrompt", "citedSourceIds")
        );
    }

    public static Map<String, Object> mockInterviewQuestionSchema() {
        return objectSchema(
                Map.of(
                        "question", stringSchema(),
                        "expectedFocusAreas", stringArraySchema(),
                        "hintsAvailable", stringArraySchema()
                ),
                List.of("question", "expectedFocusAreas", "hintsAvailable")
        );
    }

    public static Map<String, Object> answerEvaluationSchema() {
        Map<String, Object> rubricSchema = objectSchema(
                Map.of(
                        "accuracy", integerSchema(),
                        "completeness", integerSchema(),
                        "clarity", integerSchema(),
                        "depth", integerSchema()
                ),
                List.of("accuracy", "completeness", "clarity", "depth")
        );

        return objectSchema(
                Map.of(
                        "overallScore", integerSchema(),
                        "rubricScores", rubricSchema,
                        "strengths", stringArraySchema(),
                        "gaps", stringArraySchema(),
                        "idealAnswerOutline", stringSchema(),
                        "followUpQuestion", stringSchema()
                ),
                List.of("overallScore", "rubricScores", "strengths", "gaps", "idealAnswerOutline", "followUpQuestion")
        );
    }

    public static Map<String, Object> questionGeneratorSchema() {
        Map<String, Object> itemSchema = objectSchema(
                Map.of(
                        "type", stringSchema(),
                        "prompt", stringSchema(),
                        "options", stringArraySchema(),
                        "correctAnswer", stringSchema(),
                        "explanation", stringSchema(),
                        "hints", stringArraySchema()
                ),
                List.of("type", "prompt", "options", "correctAnswer", "explanation", "hints")
        );

        return objectSchema(
                Map.of(
                        "questions", Map.of(
                                "type", "ARRAY",
                                "items", itemSchema
                        ),
                        "citedSourceIds", stringArraySchema()
                ),
                List.of("questions")
        );
    }

    public static Map<String, Object> aiMentorSchema() {
        Map<String, Object> actionItemSchema = objectSchema(
                Map.of(
                        "title", stringSchema(),
                        "reason", stringSchema(),
                        "actionType", stringSchema()
                ),
                List.of("title", "reason", "actionType")
        );

        Map<String, Object> weakTopicSchema = objectSchema(
                Map.of(
                        "topicTitle", stringSchema(),
                        "observation", stringSchema()
                ),
                List.of("topicTitle", "observation")
        );

        return objectSchema(
                Map.of(
                        "summary", stringSchema(),
                        "priorityActions", Map.of("type", "ARRAY", "items", actionItemSchema),
                        "weakTopics", Map.of("type", "ARRAY", "items", weakTopicSchema),
                        "streakAdvice", stringSchema(),
                        "interviewReadinessTips", stringArraySchema()
                ),
                List.of("summary", "priorityActions", "weakTopics", "streakAdvice", "interviewReadinessTips")
        );
    }

    public static Map<String, Object> resumeAnalyzerSchema() {
        Map<String, Object> bulletSchema = objectSchema(
                Map.of(
                        "original", stringSchema(),
                        "improved", stringSchema(),
                        "reason", stringSchema()
                ),
                List.of("original", "improved", "reason")
        );
        Map<String, Object> sectionSchema = objectSchema(
                Map.of(
                        "section", stringSchema(),
                        "score", integerSchema(),
                        "feedback", stringSchema()
                ),
                List.of("section", "score", "feedback")
        );

        return objectSchema(
                Map.of(
                        "atsScore", integerSchema(),
                        "overallScore", integerSchema(),
                        "strengths", stringArraySchema(),
                        "weaknesses", stringArraySchema(),
                        "missingSections", stringArraySchema(),
                        "bulletImprovements", Map.of("type", "ARRAY", "items", bulletSchema),
                        "recommendedKeywords", stringArraySchema(),
                        "sectionFeedback", Map.of("type", "ARRAY", "items", sectionSchema)
                ),
                List.of(
                        "atsScore",
                        "overallScore",
                        "strengths",
                        "weaknesses",
                        "missingSections",
                        "bulletImprovements",
                        "recommendedKeywords",
                        "sectionFeedback"
                )
        );
    }

    public static Map<String, Object> jdMatcherSchema() {
        Map<String, Object> tailoredBulletSchema = objectSchema(
                Map.of(
                        "targetSection", stringSchema(),
                        "suggestion", stringSchema()
                ),
                List.of("targetSection", "suggestion")
        );

        return objectSchema(
                Map.of(
                        "matchPercentage", integerSchema(),
                        "overallScore", integerSchema(),
                        "matchedSkills", stringArraySchema(),
                        "missingSkills", stringArraySchema(),
                        "tailoredBullets", Map.of("type", "ARRAY", "items", tailoredBulletSchema),
                        "recommendedTopicSlugs", stringArraySchema(),
                        "actionPlan", stringArraySchema()
                ),
                List.of(
                        "matchPercentage",
                        "overallScore",
                        "matchedSkills",
                        "missingSkills",
                        "tailoredBullets",
                        "recommendedTopicSlugs",
                        "actionPlan"
                )
        );
    }

    public static Map<String, Object> topicBlueprintSchema() {
        Map<String, Object> stepSchema = objectSchema(
                Map.of(
                        "phaseLabel", stringSchema(),
                        "focusSubtopics", stringArraySchema(),
                        "actionableTasks", stringArraySchema(),
                        "estimatedDuration", stringSchema()
                ),
                List.of("phaseLabel", "focusSubtopics", "actionableTasks", "estimatedDuration")
        );

        Map<String, Object> questionSchema = objectSchema(
                Map.of(
                        "question", stringSchema(),
                        "answerHint", stringSchema()
                ),
                List.of("question", "answerHint")
        );

        return objectSchema(
                Map.of(
                        "overviewAndWhyItMatters", stringSchema(),
                        "stepByStepPlan", Map.of("type", "ARRAY", "items", stepSchema),
                        "mustKnowConcepts", stringArraySchema(),
                        "practiceAndMiniProject", stringSchema(),
                        "topInterviewQuestions", Map.of("type", "ARRAY", "items", questionSchema),
                        "citedSourceIds", stringArraySchema()
                ),
                List.of(
                        "overviewAndWhyItMatters",
                        "stepByStepPlan",
                        "mustKnowConcepts",
                        "practiceAndMiniProject",
                        "topInterviewQuestions",
                        "citedSourceIds"
                )
        );
    }

    private static Map<String, Object> objectSchema(Map<String, Object> properties, List<String> required) {
        return Map.of(
                "type", "OBJECT",
                "properties", properties,
                "required", required
        );
    }

    private static Map<String, Object> stringSchema() {
        return Map.of("type", "STRING");
    }

    private static Map<String, Object> integerSchema() {
        return Map.of("type", "INTEGER");
    }

    private static Map<String, Object> stringArraySchema() {
        return Map.of("type", "ARRAY", "items", stringSchema());
    }
}
