package com.placementcopilot.ai.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.exception.AiProviderException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class StructuredOutputValidator {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    public StructuredOutputValidator(ObjectMapper objectMapper, Validator validator) {
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    public <T> T parseAndValidate(String rawJson, Class<T> targetClass) {
        String cleaned = stripMarkdownCodeFences(rawJson);
        T parsed;
        try {
            parsed = objectMapper.readValue(cleaned, targetClass);
        } catch (Exception ex) {
            throw AiProviderException.invalidResponse(
                    "AI output was not valid JSON for " + targetClass.getSimpleName()
            );
        }

        Set<ConstraintViolation<T>> violations = validator.validate(parsed);
        if (!violations.isEmpty()) {
            String details = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw AiProviderException.invalidResponse(
                    "AI structured output validation failed: " + details
            );
        }
        return parsed;
    }

    private String stripMarkdownCodeFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }
}
