package com.placementcopilot.ai.service;

import com.placementcopilot.ai.entity.AiConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

@Component
public class PromptTemplateRegistry {

    private static final Map<String, String> FEATURE_TEMPLATES = Map.of(
            "STUDY_ASSISTANT", "prompts/study-assistant-v1.txt",
            "MOCK_INTERVIEW", "prompts/mock-interview-v1.txt",
            "ANSWER_EVALUATION", "prompts/answer-evaluation-v1.txt",
            "QUESTION_GENERATOR", "prompts/question-generator-v1.txt",
            "AI_MENTOR", "prompts/ai-mentor-v1.txt",
            "RESUME_ANALYZER", "prompts/resume-analyzer-v1.txt",
            "JD_MATCHER", "prompts/jd-matcher-v1.txt",
            "TOPIC_BLUEPRINT", "prompts/topic-blueprint-v1.txt"
    );

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public String resolveSystemPrompt(AiConfig config) {
        if (config != null && StringUtils.hasText(config.getSystemPromptOverride())) {
            return config.getSystemPromptOverride().trim();
        }
        String featureKey = config != null ? config.getFeatureKey() : "";
        String path = FEATURE_TEMPLATES.get(featureKey);
        if (path == null) {
            throw new IllegalArgumentException("No prompt template registered for feature: " + featureKey);
        }
        return cache.computeIfAbsent(path, this::loadClasspathTemplate);
    }

    public String wrapUntrustedBlock(String tagName, String rawInput) {
        String safeTag = tagName.replaceAll("[^a-zA-Z0-9_]", "");
        String sanitized = rawInput == null ? "" : rawInput
                .replace("<" + safeTag + ">", "&lt;" + safeTag + "&gt;")
                .replace("</" + safeTag + ">", "&lt;/" + safeTag + "&gt;");
        return "<" + safeTag + ">\n" + sanitized.trim() + "\n</" + safeTag + ">";
    }

    private String loadClasspathTemplate(String classpathLocation) {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        try {
            return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8).trim();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load prompt template: " + classpathLocation, ex);
        }
    }
}
