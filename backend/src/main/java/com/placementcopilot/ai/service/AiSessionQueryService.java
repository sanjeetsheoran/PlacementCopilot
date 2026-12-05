package com.placementcopilot.ai.service;

import com.placementcopilot.ai.dto.AiEvaluationDto;
import com.placementcopilot.ai.dto.AiMessageDto;
import com.placementcopilot.ai.dto.AiSessionDetailDto;
import com.placementcopilot.ai.dto.AiSessionSummaryDto;
import com.placementcopilot.ai.entity.AiSession;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.ai.repository.AiMessageRepository;
import com.placementcopilot.ai.repository.AiSessionRepository;
import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AiSessionQueryService {

    private final AiSessionRepository sessionRepository;
    private final AiMessageRepository messageRepository;
    private final AiEvaluationRepository evaluationRepository;
    private final AiDtoMapper mapper;

    public AiSessionQueryService(
            AiSessionRepository sessionRepository,
            AiMessageRepository messageRepository,
            AiEvaluationRepository evaluationRepository,
            AiDtoMapper mapper
    ) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.evaluationRepository = evaluationRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<AiSessionSummaryDto> listSessions(UUID userId, String sessionType, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<AiSession> result = StringUtils.hasText(sessionType)
                ? sessionRepository.findByUserIdAndSessionTypeWithRelations(
                        userId, sessionType.trim().toUpperCase(Locale.ROOT), pageable)
                : sessionRepository.findByUserIdWithRelations(userId, pageable);

        return PageResponse.from(result.map(mapper::toSessionSummary));
    }

    @Transactional(readOnly = true)
    public AiSessionDetailDto getSessionDetail(UUID userId, UUID sessionId) {
        AiSession session = sessionRepository.findByIdAndUserIdWithRelations(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("AI session not found"));

        List<AiMessageDto> messages = messageRepository.findBySessionIdOrderBySequenceNumberAsc(sessionId).stream()
                .map(mapper::toMessageDto)
                .toList();

        List<AiEvaluationDto> evaluations = evaluationRepository
                .findBySessionIdAndUserIdOrderByCreatedAtAsc(sessionId, userId).stream()
                .map(mapper::toEvaluationDto)
                .toList();

        return new AiSessionDetailDto(mapper.toSessionSummary(session), messages, evaluations);
    }

    @Transactional(readOnly = true)
    public PageResponse<AiEvaluationDto> listEvaluations(UUID userId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        return PageResponse.from(
                evaluationRepository.findByUserIdWithTopicOrderByCreatedAtDesc(userId, PageRequest.of(safePage, safeSize))
                        .map(mapper::toEvaluationDto)
        );
    }
}
