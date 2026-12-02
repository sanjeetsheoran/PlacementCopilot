package com.placementcopilot.roadmap.service;

import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ForbiddenException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.dto.DomainSummaryDto;
import com.placementcopilot.domain.dto.LearningResourceDto;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.DomainTopic;
import com.placementcopilot.domain.entity.LearningResource;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.SyllabusVersion;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.entity.TopicPrerequisite;
import com.placementcopilot.domain.entity.UserDomain;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.TrackReadinessDto;
import com.placementcopilot.progress.entity.UserSubtopicProgress;
import com.placementcopilot.progress.entity.UserTopicProgress;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.roadmap.dto.CompletedVaultTopicDto;
import com.placementcopilot.roadmap.dto.DomainBadgeDto;
import com.placementcopilot.roadmap.dto.PrerequisiteStatusDto;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import com.placementcopilot.roadmap.dto.RoadmapQueueItemDto;
import com.placementcopilot.roadmap.dto.RoadmapSubtopicDto;
import com.placementcopilot.roadmap.dto.RoadmapTopicDetailDto;
import com.placementcopilot.roadmap.dto.TrackStudyQueueDto;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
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
import org.springframework.util.StringUtils;

@Service
public class RoadmapService {

    public static final String ELIGIBILITY_COMPLETED = "COMPLETED";
    public static final String ELIGIBILITY_UNLOCKED = "UNLOCKED";
    public static final String ELIGIBILITY_LOCKED = "LOCKED";

    private final DomainCatalogService domainCatalogService;
    private final DomainEnrollmentService domainEnrollmentService;
    private final ProgressService progressService;

    public RoadmapService(
            DomainCatalogService domainCatalogService,
            DomainEnrollmentService domainEnrollmentService,
            ProgressService progressService
    ) {
        this.domainCatalogService = domainCatalogService;
        this.domainEnrollmentService = domainEnrollmentService;
        this.progressService = progressService;
    }

    @Transactional
    public TrackStudyQueueDto getTrackQueue(UUID userId, UUID domainId, String statusFilter) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        Domain domain = domainCatalogService.getActiveDomainOrThrow(domainId);

        List<UserDomain> enrollments = domainEnrollmentService.getActiveUserDomainEntities(userId);
        boolean enrolled = enrollments.stream().anyMatch(ud -> ud.getDomain().getId().equals(domainId));
        if (!enrolled) {
            throw new ForbiddenException("DOMAIN_NOT_ENROLLED", "You are not enrolled in this domain");
        }

        SyllabusVersion published = domainCatalogService.getRequiredPublishedVersion();
        List<UUID> enrolledDomainIds = enrollments.stream().map(ud -> ud.getDomain().getId()).toList();
        List<DomainTopic> allEnrolledMappings = domainCatalogService.getActiveDomainTopicsForDomains(
                enrolledDomainIds,
                published.getId()
        );

        Map<UUID, List<String>> sharedDomainNamesByTopic = new HashMap<>();
        List<DomainTopic> trackMappings = new ArrayList<>();
        for (DomainTopic dt : allEnrolledMappings) {
            sharedDomainNamesByTopic
                    .computeIfAbsent(dt.getTopic().getId(), k -> new ArrayList<>())
                    .add(dt.getDomain().getName());
            if (dt.getDomain().getId().equals(domainId)) {
                trackMappings.add(dt);
            }
        }

        List<UUID> topicIds = trackMappings.stream().map(dt -> dt.getTopic().getId()).toList();
        Map<UUID, List<Subtopic>> subtopicsByTopic = domainCatalogService.getActiveSubtopicsByTopicIds(topicIds);
        Map<UUID, List<TopicPrerequisite>> prereqsByTopic = domainCatalogService.getActivePrerequisitesByTopicIds(topicIds);
        Map<UUID, List<LearningResource>> resourcesByTopic = domainCatalogService.getActiveResourcesByTopicIds(topicIds);

        Set<UUID> allTopicAndPrereqIds = new HashSet<>(topicIds);
        prereqsByTopic.values().stream()
                .flatMap(List::stream)
                .forEach(tp -> allTopicAndPrereqIds.add(tp.getPrerequisiteTopic().getId()));

        List<UUID> allSubtopicIds = subtopicsByTopic.values().stream()
                .flatMap(List::stream)
                .map(Subtopic::getId)
                .toList();

        Map<UUID, UserTopicProgress> topicProgressMap = progressService.loadTopicProgressMap(userId, allTopicAndPrereqIds);
        Map<UUID, UserSubtopicProgress> subtopicProgressMap = progressService.loadSubtopicProgressMap(userId, allSubtopicIds);

        List<RoadmapQueueItemDto> builtItems = new ArrayList<>(trackMappings.size());
        UUID currentFocusTopicId = null;
        UUID firstInProgressId = null;
        UUID firstUnlockedNotStartedId = null;
        int completedTopics = 0;
        int unlockedTopics = 0;
        int lockedTopics = 0;

        for (DomainTopic dt : trackMappings) {
            Topic topic = dt.getTopic();
            UserTopicProgress utp = topicProgressMap.get(topic.getId());
            String progressStatus = utp != null ? utp.getStatus() : UserTopicProgress.STATUS_NOT_STARTED;

            List<TopicPrerequisite> prereqEdges = prereqsByTopic.getOrDefault(topic.getId(), List.of());
            List<PrerequisiteStatusDto> allPrereqs = new ArrayList<>();
            List<PrerequisiteStatusDto> blockingPrereqs = new ArrayList<>();
            for (TopicPrerequisite edge : prereqEdges) {
                Topic req = edge.getPrerequisiteTopic();
                UserTopicProgress reqUtp = topicProgressMap.get(req.getId());
                boolean reqDone = reqUtp != null && UserTopicProgress.STATUS_COMPLETED.equals(reqUtp.getStatus());
                PrerequisiteStatusDto pDto = new PrerequisiteStatusDto(req.getId(), req.getSlug(), req.getTitle(), reqDone);
                allPrereqs.add(pDto);
                if (!reqDone) {
                    blockingPrereqs.add(pDto);
                }
            }

            String eligibilityStatus;
            if (UserTopicProgress.STATUS_COMPLETED.equals(progressStatus)) {
                eligibilityStatus = ELIGIBILITY_COMPLETED;
                completedTopics++;
            } else if (!blockingPrereqs.isEmpty()) {
                eligibilityStatus = ELIGIBILITY_LOCKED;
                lockedTopics++;
            } else {
                eligibilityStatus = ELIGIBILITY_UNLOCKED;
                unlockedTopics++;
                if (UserTopicProgress.STATUS_IN_PROGRESS.equals(progressStatus) && firstInProgressId == null) {
                    firstInProgressId = topic.getId();
                } else if (UserTopicProgress.STATUS_NOT_STARTED.equals(progressStatus) && firstUnlockedNotStartedId == null) {
                    firstUnlockedNotStartedId = topic.getId();
                }
            }

            List<Subtopic> subs = subtopicsByTopic.getOrDefault(topic.getId(), List.of());
            List<RoadmapSubtopicDto> subDtos = new ArrayList<>(subs.size());
            int completedSubs = 0;
            for (Subtopic s : subs) {
                UserSubtopicProgress usp = subtopicProgressMap.get(s.getId());
                boolean done = usp != null && usp.isCompleted();
                if (done) {
                    completedSubs++;
                }
                subDtos.add(new RoadmapSubtopicDto(
                        s.getId(),
                        s.getTitle(),
                        s.getDescription(),
                        s.getDisplayOrder(),
                        s.getEstimatedMinutes(),
                        done,
                        usp != null ? usp.getCompletedAt() : null
                ));
            }

            List<LearningResourceDto> resDtos = resourcesByTopic.getOrDefault(topic.getId(), List.of())
                    .stream()
                    .map(r -> new LearningResourceDto(
                            r.getId(),
                            r.getSubtopic() != null ? r.getSubtopic().getId() : null,
                            r.getTitle(),
                            r.getResourceType(),
                            r.getUrl(),
                            r.getDifficulty(),
                            r.getDisplayOrder()
                    ))
                    .toList();

            String lockExplanation = blockingPrereqs.isEmpty()
                    ? null
                    : "Locked until prerequisite"
                            + (blockingPrereqs.size() > 1 ? "s are" : " is")
                            + " completed: "
                            + blockingPrereqs.stream().map(PrerequisiteStatusDto::title).collect(Collectors.joining(", "));

            builtItems.add(new RoadmapQueueItemDto(
                    topic.getId(),
                    topic.getSlug(),
                    topic.getTitle(),
                    topic.getDescription(),
                    topic.getWeight(),
                    topic.getEstimatedHours(),
                    topic.getDifficulty(),
                    dt.getDisplayOrder(),
                    dt.isCore(),
                    eligibilityStatus,
                    progressStatus,
                    false,
                    completedSubs,
                    subs.size(),
                    blockingPrereqs,
                    allPrereqs,
                    lockExplanation,
                    sharedDomainNamesByTopic.getOrDefault(topic.getId(), List.of()).stream().distinct().toList(),
                    subDtos,
                    resDtos,
                    utp != null ? utp.getNotes() : null,
                    utp != null ? utp.getCompletedAt() : null,
                    utp != null ? utp.getCompletionSource() : null
            ));
        }

        currentFocusTopicId = firstInProgressId != null ? firstInProgressId : firstUnlockedNotStartedId;
        final UUID focusId = currentFocusTopicId;
        List<RoadmapQueueItemDto> withFocus = builtItems.stream()
                .map(item -> item.topicId().equals(focusId)
                        ? new RoadmapQueueItemDto(
                                item.topicId(), item.slug(), item.title(), item.description(),
                                item.weight(), item.estimatedHours(), item.difficulty(),
                                item.displayOrder(), item.core(), item.eligibilityStatus(),
                                item.progressStatus(), true, item.completedSubtopics(),
                                item.totalSubtopics(), item.blockingPrerequisites(),
                                item.allPrerequisites(), item.lockExplanation(),
                                item.sharedDomainNames(), item.subtopics(), item.resources(),
                                item.notes(), item.completedAt(), item.completionSource())
                        : item)
                .toList();

        String normalizedFilter = StringUtils.hasText(statusFilter)
                ? statusFilter.trim().toUpperCase(Locale.ROOT)
                : "ALL";
        List<RoadmapQueueItemDto> filtered = switch (normalizedFilter) {
            case "ALL" -> withFocus;
            case "UNLOCKED" -> withFocus.stream()
                    .filter(i -> ELIGIBILITY_UNLOCKED.equals(i.eligibilityStatus()))
                    .toList();
            case "IN_PROGRESS" -> withFocus.stream()
                    .filter(i -> UserTopicProgress.STATUS_IN_PROGRESS.equals(i.progressStatus()))
                    .toList();
            case "LOCKED" -> withFocus.stream()
                    .filter(i -> ELIGIBILITY_LOCKED.equals(i.eligibilityStatus()))
                    .toList();
            case "COMPLETED" -> withFocus.stream()
                    .filter(i -> ELIGIBILITY_COMPLETED.equals(i.eligibilityStatus()))
                    .toList();
            default -> throw new BadRequestException("INVALID_STATUS_FILTER", "Unsupported roadmap status filter: " + statusFilter);
        };

        ReadinessSummaryDto readiness = progressService.getReadinessSummary(userId);
        BigDecimal trackReadiness = readiness.tracks().stream()
                .filter(t -> t.domainId().equals(domainId))
                .map(TrackReadinessDto::readinessPercent)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        BigDecimal totalWeight = trackMappings.stream()
                .map(dt -> dt.getTopic().getWeight())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        DomainSummaryDto domainSummary = new DomainSummaryDto(
                domain.getId(),
                domain.getSlug(),
                domain.getName(),
                domain.getDescription(),
                domain.isMandatory(),
                domain.getDefaultReadinessWeight(),
                domain.getDisplayOrder(),
                trackMappings.size(),
                totalWeight
        );

        return new TrackStudyQueueDto(
                domainSummary,
                trackReadiness,
                currentFocusTopicId,
                trackMappings.size(),
                completedTopics,
                unlockedTopics,
                lockedTopics,
                filtered
        );
    }

    @Transactional
    public RoadmapTopicDetailDto getTopicDetail(UUID userId, UUID topicId) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);

        List<UserDomain> enrollments = domainEnrollmentService.getActiveUserDomainEntities(userId);
        SyllabusVersion published = domainCatalogService.getRequiredPublishedVersion();
        List<UUID> enrolledDomainIds = enrollments.stream().map(ud -> ud.getDomain().getId()).toList();
        List<DomainTopic> enrolledMappings = domainCatalogService.getActiveDomainTopicsForDomains(
                enrolledDomainIds,
                published.getId()
        );

        List<DomainBadgeDto> containingDomains = new ArrayList<>();
        Set<UUID> seenDomainIds = new HashSet<>();
        for (DomainTopic dt : enrolledMappings) {
            if (dt.getTopic().getId().equals(topicId) && seenDomainIds.add(dt.getDomain().getId())) {
                Domain d = dt.getDomain();
                containingDomains.add(new DomainBadgeDto(d.getId(), d.getName(), d.getSlug(), d.isMandatory()));
            }
        }
        if (containingDomains.isEmpty()) {
            throw new ForbiddenException("DOMAIN_NOT_ENROLLED", "You are not enrolled in a track containing this topic");
        }

        // Evaluate via track queue for the first enrolled domain containing this topic to get exact currentFocus flag
        TrackStudyQueueDto queue = getTrackQueue(userId, containingDomains.get(0).domainId(), "ALL");
        RoadmapQueueItemDto item = queue.queueItems().stream()
                .filter(i -> i.topicId().equals(topicId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Topic not found in published syllabus"));

        boolean isFocusAnywhere = topicId.equals(queue.currentFocusTopicId());
        if (!isFocusAnywhere && containingDomains.size() > 1) {
            for (int i = 1; i < containingDomains.size(); i++) {
                TrackStudyQueueDto otherQueue = getTrackQueue(userId, containingDomains.get(i).domainId(), "ALL");
                if (topicId.equals(otherQueue.currentFocusTopicId())) {
                    isFocusAnywhere = true;
                    break;
                }
            }
        }

        return new RoadmapTopicDetailDto(
                topic.getId(),
                topic.getSlug(),
                topic.getTitle(),
                topic.getDescription(),
                topic.getWeight(),
                topic.getEstimatedHours(),
                topic.getDifficulty(),
                item.eligibilityStatus(),
                item.progressStatus(),
                isFocusAnywhere,
                item.completedSubtopics(),
                item.totalSubtopics(),
                item.blockingPrerequisites(),
                item.allPrerequisites(),
                item.lockExplanation(),
                containingDomains,
                item.subtopics(),
                item.resources(),
                item.notes(),
                item.completedAt(),
                item.completionSource()
        );
    }

    @Transactional
    public PageResponse<CompletedVaultTopicDto> getCompletedVault(
            UUID userId,
            UUID domainId,
            String search,
            int page,
            int size
    ) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        List<UserDomain> enrollments = domainEnrollmentService.getActiveUserDomainEntities(userId);
        List<UUID> enrolledDomainIds = enrollments.stream().map(ud -> ud.getDomain().getId()).toList();

        if (domainId != null && !enrolledDomainIds.contains(domainId)) {
            throw new ForbiddenException("DOMAIN_NOT_ENROLLED", "You are not enrolled in this domain");
        }

        SyllabusVersion published = domainCatalogService.getRequiredPublishedVersion();
        List<UUID> targetDomainIds = domainId != null ? List.of(domainId) : enrolledDomainIds;
        List<DomainTopic> targetMappings = domainCatalogService.getActiveDomainTopicsForDomains(
                targetDomainIds,
                published.getId()
        );
        List<DomainTopic> allEnrolledMappings = domainCatalogService.getActiveDomainTopicsForDomains(
                enrolledDomainIds,
                published.getId()
        );

        Set<UUID> allowedTopicIds = targetMappings.stream()
                .map(dt -> dt.getTopic().getId())
                .collect(Collectors.toSet());

        Map<UUID, List<DomainBadgeDto>> domainBadgesByTopic = new HashMap<>();
        for (DomainTopic dt : allEnrolledMappings) {
            Domain d = dt.getDomain();
            List<DomainBadgeDto> list = domainBadgesByTopic.computeIfAbsent(dt.getTopic().getId(), k -> new ArrayList<>());
            if (list.stream().noneMatch(b -> b.domainId().equals(d.getId()))) {
                list.add(new DomainBadgeDto(d.getId(), d.getName(), d.getSlug(), d.isMandatory()));
            }
        }

        String normalizedSearch = StringUtils.hasText(search) ? search.trim().toLowerCase(Locale.ROOT) : null;

        List<UserTopicProgress> completedRows = progressService.findCompletedTopicProgress(userId).stream()
                .filter(utp -> allowedTopicIds.contains(utp.getTopic().getId()))
                .filter(utp -> {
                    if (normalizedSearch == null) {
                        return true;
                    }
                    Topic t = utp.getTopic();
                    return (t.getTitle() != null && t.getTitle().toLowerCase(Locale.ROOT).contains(normalizedSearch))
                            || (t.getDescription() != null && t.getDescription().toLowerCase(Locale.ROOT).contains(normalizedSearch))
                            || (utp.getNotes() != null && utp.getNotes().toLowerCase(Locale.ROOT).contains(normalizedSearch));
                })
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        int totalElements = completedRows.size();
        int fromIdx = Math.min(safePage * safeSize, totalElements);
        int toIdx = Math.min(fromIdx + safeSize, totalElements);
        List<UserTopicProgress> pageSlice = completedRows.subList(fromIdx, toIdx);

        List<UUID> pageTopicIds = pageSlice.stream().map(utp -> utp.getTopic().getId()).toList();
        Map<UUID, List<Subtopic>> subtopicsByTopic = domainCatalogService.getActiveSubtopicsByTopicIds(pageTopicIds);
        Map<UUID, List<LearningResource>> resourcesByTopic = domainCatalogService.getActiveResourcesByTopicIds(pageTopicIds);
        List<UUID> pageSubIds = subtopicsByTopic.values().stream()
                .flatMap(List::stream)
                .map(Subtopic::getId)
                .toList();
        Map<UUID, UserSubtopicProgress> subProgressMap = progressService.loadSubtopicProgressMap(userId, pageSubIds);

        List<CompletedVaultTopicDto> content = pageSlice.stream().map(utp -> {
            Topic t = utp.getTopic();
            List<RoadmapSubtopicDto> subDtos = subtopicsByTopic.getOrDefault(t.getId(), List.of()).stream()
                    .map(s -> {
                        UserSubtopicProgress usp = subProgressMap.get(s.getId());
                        return new RoadmapSubtopicDto(
                                s.getId(),
                                s.getTitle(),
                                s.getDescription(),
                                s.getDisplayOrder(),
                                s.getEstimatedMinutes(),
                                usp != null && usp.isCompleted(),
                                usp != null ? usp.getCompletedAt() : null
                        );
                    })
                    .toList();
            List<LearningResourceDto> resDtos = resourcesByTopic.getOrDefault(t.getId(), List.of()).stream()
                    .map(r -> new LearningResourceDto(
                            r.getId(),
                            r.getSubtopic() != null ? r.getSubtopic().getId() : null,
                            r.getTitle(),
                            r.getResourceType(),
                            r.getUrl(),
                            r.getDifficulty(),
                            r.getDisplayOrder()
                    ))
                    .toList();
            return new CompletedVaultTopicDto(
                    t.getId(),
                    t.getSlug(),
                    t.getTitle(),
                    t.getDescription(),
                    t.getWeight(),
                    t.getDifficulty(),
                    utp.getCompletionSource(),
                    utp.getCompletedAt(),
                    utp.getNotes(),
                    domainBadgesByTopic.getOrDefault(t.getId(), List.of()),
                    subDtos,
                    resDtos
            );
        }).toList();

        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        boolean last = safePage + 1 >= totalPages;
        return new PageResponse<>(content, safePage, safeSize, totalElements, totalPages, last);
    }

    @Transactional
    public List<RecommendedTopicDto> getNextRecommended(UUID userId) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        List<UserDomain> enrollments = domainEnrollmentService.getActiveUserDomainEntities(userId);
        Map<UUID, RecommendedTopicDto> deduplicated = new LinkedHashMap<>();

        for (UserDomain ud : enrollments) {
            TrackStudyQueueDto queue = getTrackQueue(userId, ud.getDomain().getId(), "UNLOCKED");
            for (RoadmapQueueItemDto item : queue.queueItems()) {
                RecommendedTopicDto candidate = new RecommendedTopicDto(
                        item.topicId(),
                        item.slug(),
                        item.title(),
                        item.weight(),
                        item.estimatedHours(),
                        item.difficulty(),
                        item.progressStatus(),
                        item.currentFocus(),
                        item.completedSubtopics(),
                        item.totalSubtopics(),
                        ud.getDomain().getId(),
                        ud.getDomain().getName(),
                        item.sharedDomainNames()
                );
                deduplicated.merge(item.topicId(), candidate, (existing, incoming) ->
                        !existing.currentFocus() && incoming.currentFocus() ? incoming : existing);
            }
        }

        return deduplicated.values().stream()
                .sorted(Comparator
                        .comparing((RecommendedTopicDto r) -> UserTopicProgress.STATUS_IN_PROGRESS.equals(r.progressStatus()))
                        .reversed()
                        .thenComparing(Comparator.comparing(RecommendedTopicDto::currentFocus).reversed())
                        .thenComparing(RecommendedTopicDto::weight, Comparator.reverseOrder()))
                .limit(6)
                .toList();
    }
}
