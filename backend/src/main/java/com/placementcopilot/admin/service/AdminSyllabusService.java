package com.placementcopilot.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.admin.dto.AdminDomainDto;
import com.placementcopilot.admin.dto.AdminLearningResourceDto;
import com.placementcopilot.admin.dto.AdminSubtopicDto;
import com.placementcopilot.admin.dto.AdminTopicDto;
import com.placementcopilot.admin.dto.CreateDomainRequest;
import com.placementcopilot.admin.dto.CreatePrerequisiteRequest;
import com.placementcopilot.admin.dto.CreateResourceRequest;
import com.placementcopilot.admin.dto.CreateSubtopicRequest;
import com.placementcopilot.admin.dto.CreateSyllabusVersionRequest;
import com.placementcopilot.admin.dto.CreateTopicRequest;
import com.placementcopilot.admin.dto.DomainTopicMappingDto;
import com.placementcopilot.admin.dto.PrerequisiteEdgeDto;
import com.placementcopilot.admin.dto.SyllabusValidationIssueDto;
import com.placementcopilot.admin.dto.SyllabusValidationReportDto;
import com.placementcopilot.admin.dto.SyllabusVersionDto;
import com.placementcopilot.admin.dto.UpdateDomainRequest;
import com.placementcopilot.admin.dto.UpdateDomainTopicsRequest;
import com.placementcopilot.admin.dto.UpdateResourceRequest;
import com.placementcopilot.admin.dto.UpdateSubtopicRequest;
import com.placementcopilot.admin.dto.UpdateTopicRequest;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.DomainTopic;
import com.placementcopilot.domain.entity.LearningResource;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.SyllabusVersion;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.entity.TopicPrerequisite;
import com.placementcopilot.domain.repository.DomainRepository;
import com.placementcopilot.domain.repository.DomainTopicRepository;
import com.placementcopilot.domain.repository.LearningResourceRepository;
import com.placementcopilot.domain.repository.SubtopicRepository;
import com.placementcopilot.domain.repository.SyllabusVersionRepository;
import com.placementcopilot.domain.repository.TopicPrerequisiteRepository;
import com.placementcopilot.domain.repository.TopicRepository;
import com.placementcopilot.progress.repository.UserSubtopicProgressRepository;
import com.placementcopilot.progress.service.ProgressService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminSyllabusService {

    private final DomainRepository domainRepository;
    private final TopicRepository topicRepository;
    private final SubtopicRepository subtopicRepository;
    private final DomainTopicRepository domainTopicRepository;
    private final TopicPrerequisiteRepository prerequisiteRepository;
    private final LearningResourceRepository resourceRepository;
    private final SyllabusVersionRepository versionRepository;
    private final UserSubtopicProgressRepository subtopicProgressRepository;
    private final ProgressService progressService;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public AdminSyllabusService(
            DomainRepository domainRepository,
            TopicRepository topicRepository,
            SubtopicRepository subtopicRepository,
            DomainTopicRepository domainTopicRepository,
            TopicPrerequisiteRepository prerequisiteRepository,
            LearningResourceRepository resourceRepository,
            SyllabusVersionRepository versionRepository,
            UserSubtopicProgressRepository subtopicProgressRepository,
            ProgressService progressService,
            AuditLogService auditLogService,
            ObjectMapper objectMapper
    ) {
        this.domainRepository = domainRepository;
        this.topicRepository = topicRepository;
        this.subtopicRepository = subtopicRepository;
        this.domainTopicRepository = domainTopicRepository;
        this.prerequisiteRepository = prerequisiteRepository;
        this.resourceRepository = resourceRepository;
        this.versionRepository = versionRepository;
        this.subtopicProgressRepository = subtopicProgressRepository;
        this.progressService = progressService;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    // ==================== Domains ====================

    @Transactional(readOnly = true)
    public List<AdminDomainDto> listAllDomains() {
        return domainRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(this::toAdminDomainDto)
                .toList();
    }

    @Transactional
    public AdminDomainDto createDomain(CreateDomainRequest req, String ipAddress) {
        String slug = req.slug().trim().toLowerCase(Locale.ROOT);
        String name = req.name().trim();
        if (domainRepository.existsBySlugIgnoreCase(slug)) {
            throw new ConflictException("DUPLICATE_DOMAIN_SLUG", "Domain slug already exists");
        }
        if (domainRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("DUPLICATE_DOMAIN_NAME", "Domain name already exists");
        }

        Domain domain = new Domain();
        domain.setSlug(slug);
        domain.setName(name);
        domain.setDescription(req.description().trim());
        domain.setMandatory(req.mandatory());
        domain.setDefaultReadinessWeight(req.defaultReadinessWeight());
        domain.setDisplayOrder(req.displayOrder());
        domain.setActive(req.active() == null || req.active());
        domain = domainRepository.save(domain);

        AdminDomainDto after = toAdminDomainDto(domain);
        auditLogService.record("CREATE_DOMAIN", "DOMAIN", domain.getId(), null, after, ipAddress);
        progressService.evictAllReadinessCaches();
        return after;
    }

    @Transactional
    public AdminDomainDto updateDomain(UUID domainId, UpdateDomainRequest req, String ipAddress) {
        Domain domain = domainRepository.findById(domainId)
                .orElseThrow(() -> new ResourceNotFoundException("Domain not found"));
        AdminDomainDto before = toAdminDomainDto(domain);

        String trimmedName = req.name().trim();
        if (!domain.getName().equalsIgnoreCase(trimmedName) && domainRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new ConflictException("DUPLICATE_DOMAIN_NAME", "Domain name already exists");
        }
        if (domain.isMandatory() && Boolean.FALSE.equals(req.active())) {
            throw new BadRequestException("MANDATORY_DOMAIN_LOCKED", "Mandatory Common Foundation domain cannot be deactivated");
        }
        if (domain.isMandatory() && Boolean.FALSE.equals(req.mandatory())) {
            throw new BadRequestException("MANDATORY_DOMAIN_LOCKED", "Common Foundation must remain mandatory");
        }

        domain.setName(trimmedName);
        domain.setDescription(req.description().trim());
        if (req.mandatory() != null) {
            domain.setMandatory(req.mandatory());
        }
        domain.setDefaultReadinessWeight(req.defaultReadinessWeight());
        domain.setDisplayOrder(req.displayOrder());
        domain.setActive(req.active());
        domain = domainRepository.save(domain);

        AdminDomainDto after = toAdminDomainDto(domain);
        auditLogService.record("UPDATE_DOMAIN", "DOMAIN", domain.getId(), before, after, ipAddress);
        progressService.evictAllReadinessCaches();
        return after;
    }

    // ==================== Topics & Subtopics ====================

    @Transactional(readOnly = true)
    public List<AdminTopicDto> listAllTopics() {
        List<Topic> topics = topicRepository.findAllByOrderByTitleAsc();
        List<TopicPrerequisite> allPrereqs = prerequisiteRepository.findAllWithTopics();
        Map<UUID, List<UUID>> prereqMap = allPrereqs.stream()
                .collect(Collectors.groupingBy(
                        tp -> tp.getTopic().getId(),
                        Collectors.mapping(tp -> tp.getPrerequisiteTopic().getId(), Collectors.toList())
                ));

        List<SyllabusVersion> versions = versionRepository.findAllByOrderByCreatedAtDesc();
        Map<UUID, List<DomainTopicMappingDto>> mappingsByTopic = new HashMap<>();
        for (SyllabusVersion v : versions) {
            for (DomainTopic dt : domainTopicRepository.findAllByVersionWithDomainAndTopic(v.getId())) {
                mappingsByTopic.computeIfAbsent(dt.getTopic().getId(), k -> new ArrayList<>())
                        .add(toDomainTopicDto(dt));
            }
        }

        return topics.stream().map(t -> toAdminTopicDto(
                t,
                subtopicRepository.findByTopicIdOrderByDisplayOrderAscTitleAsc(t.getId()).stream()
                        .map(this::toAdminSubtopicDto)
                        .toList(),
                prereqMap.getOrDefault(t.getId(), List.of()),
                mappingsByTopic.getOrDefault(t.getId(), List.of())
        )).toList();
    }

    @Transactional
    public AdminTopicDto createTopic(CreateTopicRequest req, String ipAddress) {
        String slug = req.slug().trim().toLowerCase(Locale.ROOT);
        if (topicRepository.existsBySlugIgnoreCase(slug)) {
            throw new ConflictException("DUPLICATE_TOPIC_SLUG", "Topic slug already exists");
        }

        Topic topic = new Topic();
        topic.setSlug(slug);
        topic.setTitle(req.title().trim());
        topic.setDescription(req.description() != null ? req.description().trim() : null);
        topic.setWeight(req.weight());
        topic.setEstimatedHours(req.estimatedHours());
        topic.setDifficulty(req.difficulty());
        topic.setActive(req.active() == null || req.active());
        topic = topicRepository.save(topic);

        List<DomainTopicMappingDto> createdMappings = new ArrayList<>();
        if (req.domainAssignments() != null && !req.domainAssignments().isEmpty()) {
            Set<String> seenKeys = new HashSet<>();
            for (CreateTopicRequest.DomainAssignmentItem item : req.domainAssignments()) {
                String dedupKey = item.domainId() + ":" + item.syllabusVersionId();
                if (!seenKeys.add(dedupKey)) {
                    throw new BadRequestException("DUPLICATE_MAPPING", "Duplicate domain/version assignment in request");
                }
                Domain domain = domainRepository.findById(item.domainId())
                        .orElseThrow(() -> new ResourceNotFoundException("Domain not found: " + item.domainId()));
                SyllabusVersion version = versionRepository.findById(item.syllabusVersionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Syllabus version not found: " + item.syllabusVersionId()));
                if (SyllabusVersion.STATUS_ARCHIVED.equals(version.getStatus())) {
                    throw new BadRequestException("ARCHIVED_VERSION_READ_ONLY", "Cannot modify an archived syllabus version");
                }

                DomainTopic dt = new DomainTopic();
                dt.setDomain(domain);
                dt.setTopic(topic);
                dt.setSyllabusVersion(version);
                dt.setDisplayOrder(item.displayOrder());
                dt.setCore(item.core());
                dt = domainTopicRepository.save(dt);
                createdMappings.add(toDomainTopicDto(dt));
            }
        }

        AdminTopicDto after = toAdminTopicDto(topic, List.of(), List.of(), createdMappings);
        auditLogService.record("CREATE_TOPIC", "TOPIC", topic.getId(), null, after, ipAddress);
        progressService.evictAllReadinessCaches();
        return after;
    }

    @Transactional
    public AdminTopicDto updateTopic(UUID topicId, UpdateTopicRequest req, String ipAddress) {
        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found"));
        Map<String, Object> before = snapshotTopic(topic);

        topic.setTitle(req.title().trim());
        topic.setDescription(req.description() != null ? req.description().trim() : null);
        topic.setWeight(req.weight());
        topic.setEstimatedHours(req.estimatedHours());
        topic.setDifficulty(req.difficulty());
        topic.setActive(req.active());
        topic = topicRepository.save(topic);

        auditLogService.record("UPDATE_TOPIC", "TOPIC", topic.getId(), before, snapshotTopic(topic), ipAddress);
        progressService.evictAllReadinessCaches();
        return buildAdminTopicDto(topic);
    }

    @Transactional(readOnly = true)
    public List<DomainTopicMappingDto> getDomainTopicMappings(UUID domainId, UUID syllabusVersionId) {
        if (!domainRepository.existsById(domainId)) {
            throw new ResourceNotFoundException("Domain not found");
        }
        SyllabusVersion version = syllabusVersionId != null
                ? versionRepository.findById(syllabusVersionId)
                        .orElseThrow(() -> new ResourceNotFoundException("Syllabus version not found"))
                : versionRepository.findFirstByStatusOrderByPublishedAtDesc(SyllabusVersion.STATUS_PUBLISHED)
                        .orElseThrow(() -> new ResourceNotFoundException("No published syllabus version found"));

        return domainTopicRepository.findByDomainAndVersionWithTopic(domainId, version.getId()).stream()
                .map(this::toDomainTopicDto)
                .toList();
    }

    @Transactional
    public List<DomainTopicMappingDto> replaceDomainTopics(
            UUID domainId,
            UpdateDomainTopicsRequest req,
            String ipAddress
    ) {
        Domain domain = domainRepository.findById(domainId)
                .orElseThrow(() -> new ResourceNotFoundException("Domain not found"));
        SyllabusVersion version = versionRepository.findById(req.syllabusVersionId())
                .orElseThrow(() -> new ResourceNotFoundException("Syllabus version not found"));

        if (SyllabusVersion.STATUS_ARCHIVED.equals(version.getStatus())) {
            throw new BadRequestException("ARCHIVED_VERSION_READ_ONLY", "Cannot modify an archived syllabus version");
        }

        Set<UUID> seenTopicIds = new HashSet<>();
        for (UpdateDomainTopicsRequest.DomainTopicItem item : req.items()) {
            if (!seenTopicIds.add(item.topicId())) {
                throw new BadRequestException("DUPLICATE_MAPPING", "Duplicate topicId in domain mapping: " + item.topicId());
            }
        }

        List<DomainTopicMappingDto> before = domainTopicRepository
                .findByDomainAndVersionWithTopic(domainId, version.getId()).stream()
                .map(this::toDomainTopicDto)
                .toList();

        domainTopicRepository.deleteByDomainAndVersion(domainId, version.getId());
        domainTopicRepository.flush();

        List<DomainTopic> saved = new ArrayList<>();
        for (UpdateDomainTopicsRequest.DomainTopicItem item : req.items()) {
            Topic topic = topicRepository.findById(item.topicId())
                    .orElseThrow(() -> new ResourceNotFoundException("Topic not found: " + item.topicId()));
            DomainTopic dt = new DomainTopic();
            dt.setDomain(domain);
            dt.setTopic(topic);
            dt.setSyllabusVersion(version);
            dt.setDisplayOrder(item.displayOrder());
            dt.setCore(item.core());
            saved.add(domainTopicRepository.save(dt));
        }

        List<DomainTopicMappingDto> after = saved.stream().map(this::toDomainTopicDto).toList();
        auditLogService.record("UPDATE_DOMAIN_TOPICS", "DOMAIN_TOPIC", domainId, before, after, ipAddress);
        progressService.evictAllReadinessCaches();
        return after;
    }

    @Transactional
    public AdminSubtopicDto createSubtopic(UUID topicId, CreateSubtopicRequest req, String ipAddress) {
        Topic topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found"));
        String cleanTitle = req.title().trim();
        if (subtopicRepository.existsByTopicIdAndTitleIgnoreCase(topicId, cleanTitle)) {
            throw new ConflictException("DUPLICATE_SUBTOPIC", "Subtopic with this title already exists under this topic");
        }

        Subtopic sub = new Subtopic();
        sub.setTopic(topic);
        sub.setTitle(cleanTitle);
        sub.setDescription(req.description() != null ? req.description().trim() : null);
        sub.setDisplayOrder(req.displayOrder());
        sub.setEstimatedMinutes(req.estimatedMinutes());
        sub.setActive(true);
        sub = subtopicRepository.saveAndFlush(sub);

        progressService.recalculateTopicCompletionForTopic(topicId);
        AdminSubtopicDto after = toAdminSubtopicDto(sub);
        auditLogService.record("CREATE_SUBTOPIC", "SUBTOPIC", sub.getId(), null, after, ipAddress);
        return after;
    }

    @Transactional
    public AdminSubtopicDto updateSubtopic(UUID subtopicId, UpdateSubtopicRequest req, String ipAddress) {
        Subtopic sub = subtopicRepository.findById(subtopicId)
                .orElseThrow(() -> new ResourceNotFoundException("Subtopic not found"));
        AdminSubtopicDto before = toAdminSubtopicDto(sub);

        String cleanTitle = req.title().trim();
        if (!sub.getTitle().equalsIgnoreCase(cleanTitle)
                && subtopicRepository.existsByTopicIdAndTitleIgnoreCase(sub.getTopic().getId(), cleanTitle)) {
            throw new ConflictException("DUPLICATE_SUBTOPIC", "Subtopic with this title already exists under this topic");
        }

        sub.setTitle(cleanTitle);
        sub.setDescription(req.description() != null ? req.description().trim() : null);
        sub.setDisplayOrder(req.displayOrder());
        sub.setEstimatedMinutes(req.estimatedMinutes());
        sub.setActive(req.active());
        sub = subtopicRepository.saveAndFlush(sub);

        progressService.recalculateTopicCompletionForTopic(sub.getTopic().getId());
        AdminSubtopicDto after = toAdminSubtopicDto(sub);
        auditLogService.record("UPDATE_SUBTOPIC", "SUBTOPIC", sub.getId(), before, after, ipAddress);
        return after;
    }

    @Transactional
    public void deleteSubtopic(UUID subtopicId, String ipAddress) {
        Subtopic sub = subtopicRepository.findById(subtopicId)
                .orElseThrow(() -> new ResourceNotFoundException("Subtopic not found"));
        AdminSubtopicDto before = toAdminSubtopicDto(sub);
        UUID topicId = sub.getTopic().getId();

        if (subtopicProgressRepository.existsBySubtopicId(subtopicId)) {
            sub.setActive(false);
            subtopicRepository.saveAndFlush(sub);
            auditLogService.record("DEACTIVATE_SUBTOPIC", "SUBTOPIC", subtopicId, before, toAdminSubtopicDto(sub), ipAddress);
        } else {
            subtopicRepository.delete(sub);
            subtopicRepository.flush();
            auditLogService.record("DELETE_SUBTOPIC", "SUBTOPIC", subtopicId, before, null, ipAddress);
        }

        progressService.recalculateTopicCompletionForTopic(topicId);
    }

    // ==================== Prerequisites DAG ====================

    @Transactional(readOnly = true)
    public List<PrerequisiteEdgeDto> listPrerequisites() {
        return prerequisiteRepository.findAllWithTopics().stream()
                .map(this::toPrerequisiteDto)
                .toList();
    }

    @Transactional
    public PrerequisiteEdgeDto createPrerequisite(CreatePrerequisiteRequest req, String ipAddress) {
        if (req.topicId().equals(req.prerequisiteTopicId())) {
            throw new BadRequestException("PREREQUISITE_CYCLE", "A topic cannot depend on itself");
        }
        Topic topic = topicRepository.findById(req.topicId())
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found: " + req.topicId()));
        Topic prereq = topicRepository.findById(req.prerequisiteTopicId())
                .orElseThrow(() -> new ResourceNotFoundException("Prerequisite topic not found: " + req.prerequisiteTopicId()));

        if (!topic.isActive() || !prereq.isActive()) {
            throw new BadRequestException("INACTIVE_TOPIC", "Prerequisites can only connect active topics");
        }
        if (prerequisiteRepository.existsByTopicIdAndPrerequisiteTopicId(topic.getId(), prereq.getId())) {
            throw new ConflictException("DUPLICATE_PREREQUISITE", "Prerequisite relationship already exists");
        }

        // Cycle check: edge is (topic -> requires -> prereq).
        // If `topic` is already reachable from `prereq` following existing `requires` edges, adding this edge closes a cycle.
        List<TopicPrerequisite> existingEdges = prerequisiteRepository.findAllWithTopics();
        Map<UUID, List<UUID>> adj = new HashMap<>();
        for (TopicPrerequisite tp : existingEdges) {
            adj.computeIfAbsent(tp.getTopic().getId(), k -> new ArrayList<>())
                    .add(tp.getPrerequisiteTopic().getId());
        }
        if (isReachable(prereq.getId(), topic.getId(), adj)) {
            throw new BadRequestException(
                    "PREREQUISITE_CYCLE",
                    "Adding prerequisite '" + prereq.getTitle() + "' to '" + topic.getTitle()
                            + "' creates a circular dependency"
            );
        }

        TopicPrerequisite edge = new TopicPrerequisite();
        edge.setTopic(topic);
        edge.setPrerequisiteTopic(prereq);
        edge = prerequisiteRepository.save(edge);

        PrerequisiteEdgeDto after = toPrerequisiteDto(edge);
        auditLogService.record("CREATE_PREREQUISITE", "TOPIC_PREREQUISITE", edge.getId(), null, after, ipAddress);
        return after;
    }

    @Transactional
    public void deletePrerequisite(UUID edgeId, String ipAddress) {
        TopicPrerequisite edge = prerequisiteRepository.findById(edgeId)
                .orElseThrow(() -> new ResourceNotFoundException("Prerequisite edge not found"));
        PrerequisiteEdgeDto before = toPrerequisiteDto(edge);
        prerequisiteRepository.delete(edge);
        auditLogService.record("DELETE_PREREQUISITE", "TOPIC_PREREQUISITE", edgeId, before, null, ipAddress);
    }

    // ==================== Learning Resources ====================

    @Transactional(readOnly = true)
    public List<AdminLearningResourceDto> listResources(UUID topicId) {
        List<LearningResource> list = topicId != null
                ? resourceRepository.findByTopicIdOrderByDisplayOrderAscTitleAsc(topicId)
                : resourceRepository.findAll();
        return list.stream().map(this::toAdminResourceDto).toList();
    }

    @Transactional
    public AdminLearningResourceDto createResource(CreateResourceRequest req, String ipAddress) {
        Topic topic = topicRepository.findById(req.topicId())
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found"));
        Subtopic subtopic = null;
        if (req.subtopicId() != null) {
            subtopic = subtopicRepository.findById(req.subtopicId())
                    .orElseThrow(() -> new ResourceNotFoundException("Subtopic not found"));
            if (!subtopic.getTopic().getId().equals(topic.getId())) {
                throw new BadRequestException("SUBTOPIC_TOPIC_MISMATCH", "Subtopic does not belong to the specified topic");
            }
        }

        LearningResource r = new LearningResource();
        r.setTopic(topic);
        r.setSubtopic(subtopic);
        r.setTitle(req.title().trim());
        r.setResourceType(req.resourceType());
        r.setUrl(req.url().trim());
        r.setDifficulty(req.difficulty());
        r.setDisplayOrder(req.displayOrder());
        r.setActive(true);
        r = resourceRepository.save(r);

        AdminLearningResourceDto after = toAdminResourceDto(r);
        auditLogService.record("CREATE_RESOURCE", "LEARNING_RESOURCE", r.getId(), null, after, ipAddress);
        return after;
    }

    @Transactional
    public AdminLearningResourceDto updateResource(UUID resourceId, UpdateResourceRequest req, String ipAddress) {
        LearningResource r = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Learning resource not found"));
        AdminLearningResourceDto before = toAdminResourceDto(r);

        r.setTitle(req.title().trim());
        r.setResourceType(req.resourceType());
        r.setUrl(req.url().trim());
        r.setDifficulty(req.difficulty());
        r.setDisplayOrder(req.displayOrder());
        r.setActive(req.active());
        r = resourceRepository.save(r);

        AdminLearningResourceDto after = toAdminResourceDto(r);
        auditLogService.record("UPDATE_RESOURCE", "LEARNING_RESOURCE", r.getId(), before, after, ipAddress);
        return after;
    }

    @Transactional
    public void deleteResource(UUID resourceId, String ipAddress) {
        LearningResource r = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Learning resource not found"));
        AdminLearningResourceDto before = toAdminResourceDto(r);
        resourceRepository.delete(r);
        auditLogService.record("DELETE_RESOURCE", "LEARNING_RESOURCE", resourceId, before, null, ipAddress);
    }

    // ==================== Syllabus Versions & Validation ====================

    @Transactional(readOnly = true)
    public List<SyllabusVersionDto> listSyllabusVersions() {
        return versionRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(v -> toVersionDto(v, domainTopicRepository.findAllByVersionWithDomainAndTopic(v.getId()).size()))
                .toList();
    }

    @Transactional
    public SyllabusVersionDto createSyllabusVersion(CreateSyllabusVersionRequest req, String ipAddress) {
        String code = req.versionCode().trim();
        if (versionRepository.findByVersionCodeIgnoreCase(code).isPresent()) {
            throw new ConflictException("DUPLICATE_VERSION_CODE", "Syllabus version code already exists");
        }

        SyllabusVersion version = new SyllabusVersion();
        version.setVersionCode(code);
        version.setTitle(req.title().trim());
        version.setDescription(req.description() != null ? req.description().trim() : null);
        version.setStatus(SyllabusVersion.STATUS_DRAFT);
        version = versionRepository.save(version);

        long count = 0;
        if (req.cloneFromVersionId() != null) {
            SyllabusVersion source = versionRepository.findById(req.cloneFromVersionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Source syllabus version not found"));
            List<DomainTopic> sourceMappings = domainTopicRepository.findAllByVersionWithDomainAndTopic(source.getId());
            for (DomainTopic src : sourceMappings) {
                DomainTopic copy = new DomainTopic();
                copy.setDomain(src.getDomain());
                copy.setTopic(src.getTopic());
                copy.setSyllabusVersion(version);
                copy.setDisplayOrder(src.getDisplayOrder());
                copy.setCore(src.isCore());
                domainTopicRepository.save(copy);
                count++;
            }
        }

        SyllabusVersionDto after = toVersionDto(version, count);
        auditLogService.record("CREATE_SYLLABUS_VERSION", "SYLLABUS_VERSION", version.getId(), null, after, ipAddress);
        return after;
    }

    @Transactional(readOnly = true)
    public SyllabusValidationReportDto validateSyllabusVersion(UUID versionId) {
        SyllabusVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Syllabus version not found"));

        List<DomainTopic> mappings = domainTopicRepository.findAllByVersionWithDomainAndTopic(versionId);
        List<SyllabusValidationIssueDto> issues = new ArrayList<>();

        if (mappings.isEmpty()) {
            issues.add(new SyllabusValidationIssueDto(
                    "EMPTY_SYLLABUS",
                    "Syllabus version has no domain-topic mappings",
                    "SYLLABUS_VERSION",
                    versionId,
                    version.getVersionCode()
            ));
        }

        Set<String> seenPairs = new HashSet<>();
        Map<UUID, Topic> uniqueTopics = new LinkedHashMap<>();

        for (DomainTopic dt : mappings) {
            Topic t = dt.getTopic();
            Domain d = dt.getDomain();
            String pairKey = d.getId() + ":" + t.getId();
            if (!seenPairs.add(pairKey)) {
                issues.add(new SyllabusValidationIssueDto(
                        "DUPLICATE_MAPPING",
                        "Duplicate mapping of topic '" + t.getTitle() + "' in domain '" + d.getName() + "'",
                        "DOMAIN_TOPIC",
                        dt.getId(),
                        t.getTitle()
                ));
            }
            if (dt.getDisplayOrder() == null || dt.getDisplayOrder() < 0) {
                issues.add(new SyllabusValidationIssueDto(
                        "INVALID_ORDER",
                        "Display order must be >= 0 for topic '" + t.getTitle() + "'",
                        "DOMAIN_TOPIC",
                        dt.getId(),
                        t.getTitle()
                ));
            }
            if (!t.isActive()) {
                issues.add(new SyllabusValidationIssueDto(
                        "INACTIVE_TOPIC_MAPPED",
                        "Inactive topic '" + t.getTitle() + "' is mapped to domain '" + d.getName() + "'",
                        "TOPIC",
                        t.getId(),
                        t.getTitle()
                ));
            }
            uniqueTopics.putIfAbsent(t.getId(), t);
        }

        // Validate each unique mapped topic
        List<UUID> topicIds = new ArrayList<>(uniqueTopics.keySet());
        Map<UUID, List<Subtopic>> subtopicsByTopic = topicIds.isEmpty()
                ? Map.of()
                : subtopicRepository.findByTopicIdInAndActiveTrueOrderByDisplayOrderAscTitleAsc(topicIds).stream()
                        .collect(Collectors.groupingBy(s -> s.getTopic().getId()));

        for (Topic t : uniqueTopics.values()) {
            if (t.getWeight() == null || t.getWeight().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add(new SyllabusValidationIssueDto(
                        "INVALID_WEIGHT",
                        "Topic '" + t.getTitle() + "' must have weight > 0",
                        "TOPIC",
                        t.getId(),
                        t.getTitle()
                ));
            }
            List<Subtopic> activeSubs = subtopicsByTopic.getOrDefault(t.getId(), List.of());
            if (activeSubs.isEmpty()) {
                issues.add(new SyllabusValidationIssueDto(
                        "SUBTOPICS_REQUIRED",
                        "Topic '" + t.getTitle() + "' must have at least one active subtopic",
                        "TOPIC",
                        t.getId(),
                        t.getTitle()
                ));
            }
        }

        // Validate prerequisite graph (missing/inactive references, missing in version, and cycle detection)
        List<TopicPrerequisite> allEdges = prerequisiteRepository.findAllWithTopics();
        Map<UUID, List<UUID>> adj = new HashMap<>();
        for (TopicPrerequisite edge : allEdges) {
            Topic t = edge.getTopic();
            Topic req = edge.getPrerequisiteTopic();
            if (!t.isActive() || !req.isActive()) {
                issues.add(new SyllabusValidationIssueDto(
                        "INACTIVE_PREREQUISITE_REF",
                        "Prerequisite edge references an inactive topic: " + t.getTitle() + " -> " + req.getTitle(),
                        "TOPIC_PREREQUISITE",
                        edge.getId(),
                        t.getTitle()
                ));
            }
            if (uniqueTopics.containsKey(t.getId()) && !uniqueTopics.containsKey(req.getId())) {
                issues.add(new SyllabusValidationIssueDto(
                        "MISSING_PREREQUISITE_IN_VERSION",
                        "Topic '" + t.getTitle() + "' requires prerequisite '" + req.getTitle()
                                + "' which is not mapped in version '" + version.getVersionCode() + "'",
                        "TOPIC_PREREQUISITE",
                        edge.getId(),
                        t.getTitle()
                ));
            }
            adj.computeIfAbsent(t.getId(), k -> new ArrayList<>()).add(req.getId());
        }

        if (hasCycle(adj)) {
            issues.add(new SyllabusValidationIssueDto(
                    "PREREQUISITE_CYCLE",
                    "Circular dependency detected in topic prerequisites graph",
                    "SYLLABUS_VERSION",
                    versionId,
                    version.getVersionCode()
            ));
        }

        return new SyllabusValidationReportDto(
                version.getId(),
                version.getVersionCode(),
                issues.isEmpty(),
                mappings.size(),
                uniqueTopics.size(),
                issues
        );
    }

    @Transactional
    public SyllabusVersionDto publishSyllabusVersion(
            UUID versionId,
            UUID adminUserId,
            String ipAddress
    ) {
        SyllabusVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Syllabus version not found"));

        if (SyllabusVersion.STATUS_ARCHIVED.equals(version.getStatus())) {
            throw new BadRequestException("ARCHIVED_VERSION_CANNOT_PUBLISH", "Archived syllabus version cannot be published directly");
        }

        SyllabusValidationReportDto report = validateSyllabusVersion(versionId);
        if (!report.valid()) {
            String summary = report.issues().stream()
                    .map(i -> i.code() + ": " + i.message())
                    .limit(5)
                    .collect(Collectors.joining("; "));
            throw new BadRequestException("SYLLABUS_VALIDATION_FAILED", "Syllabus validation failed: " + summary);
        }

        // Archive currently published version(s) other than this one
        for (SyllabusVersion existing : versionRepository.findAllByOrderByCreatedAtDesc()) {
            if (SyllabusVersion.STATUS_PUBLISHED.equals(existing.getStatus()) && !existing.getId().equals(versionId)) {
                existing.setStatus(SyllabusVersion.STATUS_ARCHIVED);
                versionRepository.save(existing);
            }
        }

        List<DomainTopicMappingDto> snapshotMappings = domainTopicRepository
                .findAllByVersionWithDomainAndTopic(versionId).stream()
                .map(this::toDomainTopicDto)
                .toList();

        version.setStatus(SyllabusVersion.STATUS_PUBLISHED);
        version.setPublishedAt(Instant.now());
        version.setPublishedBy(adminUserId);
        version.setSnapshotJson(serializeSnapshot(snapshotMappings));
        version = versionRepository.save(version);

        SyllabusVersionDto after = toVersionDto(version, snapshotMappings.size());
        auditLogService.record("PUBLISH_SYLLABUS", "SYLLABUS_VERSION", versionId, null, after, ipAddress);
        progressService.evictAllReadinessCaches();
        return after;
    }

    @Transactional
    public SyllabusVersionDto deactivateSyllabusVersion(UUID versionId, String ipAddress) {
        SyllabusVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Syllabus version not found"));
        long mappedCount = domainTopicRepository.findAllByVersionWithDomainAndTopic(versionId).size();
        SyllabusVersionDto before = toVersionDto(version, mappedCount);

        version.setStatus(SyllabusVersion.STATUS_ARCHIVED);
        version = versionRepository.save(version);

        SyllabusVersionDto after = toVersionDto(version, mappedCount);
        auditLogService.record("DEACTIVATE_SYLLABUS", "SYLLABUS_VERSION", versionId, before, after, ipAddress);
        progressService.evictAllReadinessCaches();
        return after;
    }

    // ==================== Helpers ====================

    private boolean isReachable(UUID start, UUID target, Map<UUID, List<UUID>> adj) {
        Set<UUID> visited = new HashSet<>();
        Deque<UUID> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            UUID curr = stack.pop();
            if (curr.equals(target)) {
                return true;
            }
            if (visited.add(curr)) {
                for (UUID next : adj.getOrDefault(curr, List.of())) {
                    if (!visited.contains(next)) {
                        stack.push(next);
                    }
                }
            }
        }
        return false;
    }

    private boolean hasCycle(Map<UUID, List<UUID>> adj) {
        Map<UUID, Integer> state = new HashMap<>(); // 0 = unvisited, 1 = visiting, 2 = visited
        for (UUID node : adj.keySet()) {
            if (state.getOrDefault(node, 0) == 0 && dfsCycle(node, adj, state)) {
                return true;
            }
        }
        return false;
    }

    private boolean dfsCycle(UUID node, Map<UUID, List<UUID>> adj, Map<UUID, Integer> state) {
        state.put(node, 1);
        for (UUID next : adj.getOrDefault(node, List.of())) {
            int nextState = state.getOrDefault(next, 0);
            if (nextState == 1) {
                return true;
            }
            if (nextState == 0 && dfsCycle(next, adj, state)) {
                return true;
            }
        }
        state.put(node, 2);
        return false;
    }

    private AdminTopicDto buildAdminTopicDto(Topic topic) {
        List<AdminSubtopicDto> subs = subtopicRepository
                .findByTopicIdOrderByDisplayOrderAscTitleAsc(topic.getId()).stream()
                .map(this::toAdminSubtopicDto)
                .toList();
        List<UUID> prereqIds = prerequisiteRepository.findActivePrerequisitesForTopic(topic.getId()).stream()
                .map(tp -> tp.getPrerequisiteTopic().getId())
                .toList();
        List<DomainTopicMappingDto> mappings = new ArrayList<>();
        for (SyllabusVersion v : versionRepository.findAllByOrderByCreatedAtDesc()) {
            for (DomainTopic dt : domainTopicRepository.findAllByVersionWithDomainAndTopic(v.getId())) {
                if (dt.getTopic().getId().equals(topic.getId())) {
                    mappings.add(toDomainTopicDto(dt));
                }
            }
        }
        return toAdminTopicDto(topic, subs, prereqIds, mappings);
    }

    private AdminDomainDto toAdminDomainDto(Domain d) {
        return new AdminDomainDto(
                d.getId(),
                d.getSlug(),
                d.getName(),
                d.getDescription(),
                d.isMandatory(),
                d.getDefaultReadinessWeight(),
                d.getDisplayOrder(),
                d.isActive(),
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }

    private AdminSubtopicDto toAdminSubtopicDto(Subtopic s) {
        return new AdminSubtopicDto(
                s.getId(),
                s.getTopic().getId(),
                s.getTitle(),
                s.getDescription(),
                s.getDisplayOrder(),
                s.getEstimatedMinutes(),
                s.isActive()
        );
    }

    private AdminTopicDto toAdminTopicDto(
            Topic t,
            List<AdminSubtopicDto> subtopics,
            List<UUID> prerequisiteTopicIds,
            List<DomainTopicMappingDto> mappings
    ) {
        return new AdminTopicDto(
                t.getId(),
                t.getSlug(),
                t.getTitle(),
                t.getDescription(),
                t.getWeight(),
                t.getEstimatedHours(),
                t.getDifficulty(),
                t.isActive(),
                subtopics,
                prerequisiteTopicIds,
                mappings
        );
    }

    private DomainTopicMappingDto toDomainTopicDto(DomainTopic dt) {
        return new DomainTopicMappingDto(
                dt.getId(),
                dt.getDomain().getId(),
                dt.getDomain().getName(),
                dt.getDomain().getSlug(),
                dt.getTopic().getId(),
                dt.getTopic().getTitle(),
                dt.getTopic().getSlug(),
                dt.getSyllabusVersion().getId(),
                dt.getSyllabusVersion().getVersionCode(),
                dt.getDisplayOrder(),
                dt.isCore()
        );
    }

    private PrerequisiteEdgeDto toPrerequisiteDto(TopicPrerequisite tp) {
        return new PrerequisiteEdgeDto(
                tp.getId(),
                tp.getTopic().getId(),
                tp.getTopic().getTitle(),
                tp.getTopic().getSlug(),
                tp.getPrerequisiteTopic().getId(),
                tp.getPrerequisiteTopic().getTitle(),
                tp.getPrerequisiteTopic().getSlug()
        );
    }

    private AdminLearningResourceDto toAdminResourceDto(LearningResource r) {
        return new AdminLearningResourceDto(
                r.getId(),
                r.getTopic().getId(),
                r.getSubtopic() != null ? r.getSubtopic().getId() : null,
                r.getTitle(),
                r.getResourceType(),
                r.getUrl(),
                r.getDifficulty(),
                r.getDisplayOrder(),
                r.isActive()
        );
    }

    private SyllabusVersionDto toVersionDto(SyllabusVersion v, long mappedCount) {
        return new SyllabusVersionDto(
                v.getId(),
                v.getVersionCode(),
                v.getTitle(),
                v.getDescription(),
                v.getStatus(),
                v.getPublishedAt(),
                v.getPublishedBy(),
                mappedCount,
                v.getCreatedAt()
        );
    }

    private Map<String, Object> snapshotTopic(Topic t) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", t.getId());
        map.put("slug", t.getSlug());
        map.put("title", t.getTitle());
        map.put("weight", t.getWeight());
        map.put("estimatedHours", t.getEstimatedHours());
        map.put("difficulty", t.getDifficulty());
        map.put("active", t.isActive());
        return map;
    }

    private String serializeSnapshot(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "[]";
        }
    }
}
