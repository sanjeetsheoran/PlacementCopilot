package com.placementcopilot.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.ai.dto.AiEvaluationDto;
import com.placementcopilot.ai.dto.AiMessageDto;
import com.placementcopilot.ai.dto.AiSessionSummaryDto;
import com.placementcopilot.ai.dto.RubricScoresDto;
import com.placementcopilot.ai.entity.AiEvaluation;
import com.placementcopilot.ai.entity.AiMessage;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.rag.dto.RagCitationDto;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AiDtoMapper {

    private final ObjectMapper objectMapper;

    public AiDtoMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public AiSessionSummaryDto toSessionSummary(AiSession s) {
        return new AiSessionSummaryDto(
                s.getId(),
                s.getSessionType(),
                s.getDomain() != null ? s.getDomain().getId() : null,
                s.getDomain() != null ? s.getDomain().getName() : null,
                s.getTopic() != null ? s.getTopic().getId() : null,
                s.getTopic() != null ? s.getTopic().getTitle() : null,
                s.getTitle(),
                s.getStatus(),
                s.getCreatedAt(),
                s.getUpdatedAt()
        );
    }

    public AiMessageDto toMessageDto(AiMessage m) {
        List<String> citations = List.of();
        List<RagCitationDto> verifiedCitations = List.of();
        if (StringUtils.hasText(m.getCitationsJson())) {
            try {
                JsonNode arr = objectMapper.readTree(m.getCitationsJson());
                if (arr.isArray() && !arr.isEmpty()) {
                    if (arr.get(0).isTextual()) {
                        citations = objectMapper.readValue(m.getCitationsJson(), new TypeReference<>() {
                        });
                    } else if (arr.get(0).isObject()) {
                        verifiedCitations = objectMapper.readValue(m.getCitationsJson(), new TypeReference<>() {
                        });
                        citations = verifiedCitations.stream().map(RagCitationDto::sourceId).toList();
                    }
                }
            } catch (JsonProcessingException ignored) {
                citations = List.of();
                verifiedCitations = List.of();
            }
        }
        return new AiMessageDto(
                m.getId(),
                m.getRole(),
                m.getContent(),
                m.getStructuredPayload(),
                citations,
                verifiedCitations,
                m.getSequenceNumber(),
                m.getCreatedAt()
        );
    }

    public AiEvaluationDto toEvaluationDto(AiEvaluation e) {
        RubricScoresDto rubric = parseJson(e.getRubricScoresJson(), RubricScoresDto.class,
                new RubricScoresDto(0, 0, 0, 0));
        EvaluationFeedbackJson feedback = parseJson(e.getFeedbackJson(), EvaluationFeedbackJson.class,
                new EvaluationFeedbackJson(List.of(), List.of(), "", ""));

        return new AiEvaluationDto(
                e.getId(),
                e.getSession() != null ? e.getSession().getId() : null,
                e.getTopic() != null ? e.getTopic().getId() : null,
                e.getTopic() != null ? e.getTopic().getTitle() : null,
                e.getEvaluationType(),
                e.getQuestionText(),
                e.getUserAnswer(),
                e.getOverallScore(),
                rubric,
                feedback.strengths() != null ? feedback.strengths() : List.of(),
                feedback.gaps() != null ? feedback.gaps() : List.of(),
                feedback.idealAnswerOutline(),
                feedback.followUpQuestion(),
                e.getModelUsed(),
                e.getCreatedAt()
        );
    }

    public String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize AI JSON payload", ex);
        }
    }

    public Map<String, Object> readMap(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException ex) {
            return Map.of();
        }
    }

    private <T> T parseJson(String json, Class<T> clazz, T fallback) {
        if (!StringUtils.hasText(json)) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException ex) {
            return fallback;
        }
    }

    public record EvaluationFeedbackJson(
            List<String> strengths,
            List<String> gaps,
            String idealAnswerOutline,
            String followUpQuestion
    ) {
    }
}
