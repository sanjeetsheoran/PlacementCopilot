package com.placementcopilot.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.admin.dto.AuditLogDto;
import com.placementcopilot.admin.entity.AuditLog;
import com.placementcopilot.admin.repository.AuditLogRepository;
import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.security.AuthenticatedUserPrincipal;
import com.placementcopilot.common.security.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(
            String action,
            String entityType,
            UUID entityId,
            Object beforeState,
            Object afterState,
            String ipAddress
    ) {
        AuthenticatedUserPrincipal actor = SecurityUtils.getCurrentPrincipal();
        AuditLog log = new AuditLog();
        log.setActorUserId(actor.getUserId());
        log.setActorEmail(actor.getEmail());
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setBeforeState(toJson(beforeState));
        log.setAfterState(toJson(afterState));
        log.setIpAddress(truncate(ipAddress, 45));
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> search(UUID actorId, String action, String entityType, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (actorId != null) {
                predicates.add(cb.equal(root.get("actorUserId"), actorId));
            }
            if (StringUtils.hasText(action)) {
                predicates.add(cb.equal(cb.lower(root.get("action")), action.trim().toLowerCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(entityType)) {
                predicates.add(cb.equal(cb.lower(root.get("entityType")), entityType.trim().toLowerCase(Locale.ROOT)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(
                auditLogRepository.findAll(spec, pageable)
                        .map(a -> new AuditLogDto(
                                a.getId(),
                                a.getActorUserId(),
                                a.getActorEmail(),
                                a.getAction(),
                                a.getEntityType(),
                                a.getEntityId(),
                                a.getBeforeState(),
                                a.getAfterState(),
                                a.getIpAddress(),
                                a.getCreatedAt()
                        ))
        );
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return String.valueOf(value);
        }
    }

    private String truncate(String val, int max) {
        if (val == null) {
            return null;
        }
        return val.length() <= max ? val : val.substring(0, max);
    }
}
