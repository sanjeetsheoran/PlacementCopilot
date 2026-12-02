package com.placementcopilot.domain.service;

import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.dto.DomainSummaryDto;
import com.placementcopilot.domain.dto.DomainSyllabusDto;
import com.placementcopilot.domain.dto.LearningResourceDto;
import com.placementcopilot.domain.dto.SyllabusSubtopicDto;
import com.placementcopilot.domain.dto.SyllabusTopicDto;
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
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DomainCatalogService {

    private final DomainRepository domainRepository;
    private final SyllabusVersionRepository syllabusVersionRepository;
    private final DomainTopicRepository domainTopicRepository;
    private final TopicRepository topicRepository;
    private final SubtopicRepository subtopicRepository;
    private final TopicPrerequisiteRepository prerequisiteRepository;
    private final LearningResourceRepository resourceRepository;

    public DomainCatalogService(
            DomainRepository domainRepository,
            SyllabusVersionRepository syllabusVersionRepository,
            DomainTopicRepository domainTopicRepository,
            TopicRepository topicRepository,
            SubtopicRepository subtopicRepository,
            TopicPrerequisiteRepository prerequisiteRepository,
            LearningResourceRepository resourceRepository
    ) {
        this.domainRepository = domainRepository;
        this.syllabusVersionRepository = syllabusVersionRepository;
        this.domainTopicRepository = domainTopicRepository;
        this.topicRepository = topicRepository;
        this.subtopicRepository = subtopicRepository;
        this.prerequisiteRepository = prerequisiteRepository;
        this.resourceRepository = resourceRepository;
    }

    @Transactional(readOnly = true)
    public Optional<SyllabusVersion> findPublishedVersion() {
        return syllabusVersionRepository.findFirstByStatusOrderByPublishedAtDesc(SyllabusVersion.STATUS_PUBLISHED);
    }

    @Transactional(readOnly = true)
    public SyllabusVersion getRequiredPublishedVersion() {
        return findPublishedVersion()
                .orElseThrow(() -> new ResourceNotFoundException("No active published syllabus version"));
    }

    @Transactional(readOnly = true)
    public List<DomainSummaryDto> listActiveDomains() {
        List<Domain> domains = domainRepository.findAllByActiveTrueOrderByDisplayOrderAscNameAsc();
        var publishedOpt = syllabusVersionRepository
                .findFirstByStatusOrderByPublishedAtDesc(SyllabusVersion.STATUS_PUBLISHED);

        Map<UUID, List<DomainTopic>> topicsByDomain = publishedOpt
                .map(version -> domainTopicRepository.findAllByVersionWithDomainAndTopic(version.getId())
                        .stream()
                        .filter(dt -> dt.getTopic().isActive())
                        .collect(Collectors.groupingBy(dt -> dt.getDomain().getId())))
                .orElse(Map.of());

        return domains.stream().map(domain -> {
            List<DomainTopic> dts = topicsByDomain.getOrDefault(domain.getId(), List.of());
            BigDecimal totalWeight = dts.stream()
                    .map(dt -> dt.getTopic().getWeight())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return toSummaryDto(domain, dts.size(), totalWeight);
        }).toList();
    }

    @Transactional(readOnly = true)
    public DomainSyllabusDto getPublishedDomainSyllabus(UUID domainId) {
        Domain domain = getActiveDomainOrThrow(domainId);
        SyllabusVersion version = getRequiredPublishedVersion();
        List<DomainTopic> mappings = domainTopicRepository.findActiveByDomainAndVersion(domainId, version.getId());

        List<UUID> topicIds = mappings.stream().map(dt -> dt.getTopic().getId()).toList();
        Map<UUID, List<Subtopic>> subtopicsByTopic = getActiveSubtopicsByTopicIds(topicIds);
        Map<UUID, List<TopicPrerequisite>> prereqsByTopic = getActivePrerequisitesByTopicIds(topicIds);
        Map<UUID, List<LearningResource>> resourcesByTopic = getActiveResourcesByTopicIds(topicIds);

        BigDecimal totalWeight = mappings.stream()
                .map(dt -> dt.getTopic().getWeight())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<SyllabusTopicDto> topicDtos = mappings.stream().map(dt -> {
            Topic topic = dt.getTopic();
            List<SyllabusSubtopicDto> subDtos = subtopicsByTopic.getOrDefault(topic.getId(), List.of())
                    .stream()
                    .map(s -> new SyllabusSubtopicDto(
                            s.getId(), s.getTitle(), s.getDescription(), s.getDisplayOrder(), s.getEstimatedMinutes()))
                    .toList();
            List<UUID> prereqIds = prereqsByTopic.getOrDefault(topic.getId(), List.of())
                    .stream()
                    .map(tp -> tp.getPrerequisiteTopic().getId())
                    .toList();
            List<LearningResourceDto> resDtos = resourcesByTopic.getOrDefault(topic.getId(), List.of())
                    .stream()
                    .map(r -> new LearningResourceDto(
                            r.getId(),
                            r.getSubtopic() != null ? r.getSubtopic().getId() : null,
                            r.getTitle(),
                            r.getResourceType(),
                            r.getUrl(),
                            r.getDifficulty(),
                            r.getDisplayOrder()))
                    .toList();

            return new SyllabusTopicDto(
                    topic.getId(),
                    topic.getSlug(),
                    topic.getTitle(),
                    topic.getDescription(),
                    topic.getWeight(),
                    topic.getEstimatedHours(),
                    topic.getDifficulty(),
                    dt.getDisplayOrder(),
                    dt.isCore(),
                    prereqIds,
                    subDtos,
                    resDtos
            );
        }).toList();

        return new DomainSyllabusDto(
                toSummaryDto(domain, mappings.size(), totalWeight),
                version.getId(),
                version.getVersionCode(),
                version.getTitle(),
                topicDtos
        );
    }

    @Transactional(readOnly = true)
    public Domain getActiveDomainOrThrow(UUID domainId) {
        return domainRepository.findById(domainId)
                .filter(Domain::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Active domain not found"));
    }

    @Transactional(readOnly = true)
    public Topic getActiveTopicOrThrow(UUID topicId) {
        return topicRepository.findById(topicId)
                .filter(Topic::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Active topic not found"));
    }

    @Transactional(readOnly = true)
    public Subtopic getActiveSubtopicOrThrow(UUID subtopicId) {
        Subtopic subtopic = subtopicRepository.findById(subtopicId)
                .filter(Subtopic::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Active subtopic not found"));
        if (!subtopic.getTopic().isActive()) {
            throw new ResourceNotFoundException("Active parent topic not found");
        }
        return subtopic;
    }

    @Transactional(readOnly = true)
    public List<DomainTopic> getActiveDomainTopicsForDomains(List<UUID> domainIds, UUID syllabusVersionId) {
        if (domainIds.isEmpty()) {
            return List.of();
        }
        return domainTopicRepository.findActiveByDomainsAndVersion(domainIds, syllabusVersionId);
    }

    @Transactional(readOnly = true)
    public List<Subtopic> getActiveSubtopicsForTopic(UUID topicId) {
        return subtopicRepository.findByTopicIdAndActiveTrueOrderByDisplayOrderAscTitleAsc(topicId);
    }

    @Transactional(readOnly = true)
    public Map<UUID, List<Subtopic>> getActiveSubtopicsByTopicIds(List<UUID> topicIds) {
        if (topicIds.isEmpty()) {
            return Map.of();
        }
        return subtopicRepository.findByTopicIdInAndActiveTrueOrderByDisplayOrderAscTitleAsc(topicIds)
                .stream()
                .collect(Collectors.groupingBy(s -> s.getTopic().getId()));
    }

    @Transactional(readOnly = true)
    public List<TopicPrerequisite> getActivePrerequisitesForTopic(UUID topicId) {
        return prerequisiteRepository.findActivePrerequisitesForTopic(topicId);
    }

    @Transactional(readOnly = true)
    public Map<UUID, List<TopicPrerequisite>> getActivePrerequisitesByTopicIds(List<UUID> topicIds) {
        if (topicIds.isEmpty()) {
            return Map.of();
        }
        return prerequisiteRepository.findActivePrerequisitesForTopics(topicIds)
                .stream()
                .collect(Collectors.groupingBy(tp -> tp.getTopic().getId()));
    }

    @Transactional(readOnly = true)
    public Map<UUID, List<LearningResource>> getActiveResourcesByTopicIds(List<UUID> topicIds) {
        if (topicIds.isEmpty()) {
            return Map.of();
        }
        return resourceRepository.findByTopicIdInAndActiveTrueOrderByDisplayOrderAsc(topicIds)
                .stream()
                .collect(Collectors.groupingBy(r -> r.getTopic().getId()));
    }

    private DomainSummaryDto toSummaryDto(Domain domain, long topicCount, BigDecimal totalWeight) {
        return new DomainSummaryDto(
                domain.getId(),
                domain.getSlug(),
                domain.getName(),
                domain.getDescription(),
                domain.isMandatory(),
                domain.getDefaultReadinessWeight(),
                domain.getDisplayOrder(),
                topicCount,
                totalWeight
        );
    }
}
