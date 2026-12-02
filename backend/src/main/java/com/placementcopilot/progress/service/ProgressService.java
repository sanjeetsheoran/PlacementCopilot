package com.placementcopilot.progress.service;

import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.ForbiddenException;
import com.placementcopilot.domain.entity.DomainTopic;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.SyllabusVersion;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.entity.TopicPrerequisite;
import com.placementcopilot.domain.entity.UserDomain;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.SubtopicToggleResponse;
import com.placementcopilot.progress.dto.TopicNotesResponse;
import com.placementcopilot.progress.dto.TopicToggleResponse;
import com.placementcopilot.progress.dto.TrackReadinessDto;
import com.placementcopilot.progress.entity.UserSubtopicProgress;
import com.placementcopilot.progress.entity.UserTopicProgress;
import com.placementcopilot.progress.repository.UserSubtopicProgressRepository;
import com.placementcopilot.progress.repository.UserTopicProgressRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgressService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int CALC_SCALE = 8;

    private final DomainCatalogService domainCatalogService;
    private final DomainEnrollmentService domainEnrollmentService;
    private final UserTopicProgressRepository topicProgressRepository;
    private final UserSubtopicProgressRepository subtopicProgressRepository;
    private final ReadinessCacheService readinessCacheService;

    public ProgressService(
            DomainCatalogService domainCatalogService,
            DomainEnrollmentService domainEnrollmentService,
            UserTopicProgressRepository topicProgressRepository,
            UserSubtopicProgressRepository subtopicProgressRepository,
            ReadinessCacheService readinessCacheService
    ) {
        this.domainCatalogService = domainCatalogService;
        this.domainEnrollmentService = domainEnrollmentService;
        this.topicProgressRepository = topicProgressRepository;
        this.subtopicProgressRepository = subtopicProgressRepository;
        this.readinessCacheService = readinessCacheService;
    }

    @Transactional
    public SubtopicToggleResponse toggleSubtopic(UUID userId, UUID subtopicId, boolean completed) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        Subtopic subtopic = domainCatalogService.getActiveSubtopicOrThrow(subtopicId);
        Topic topic = subtopic.getTopic();

        assertTopicInEnrolledDomains(userId, topic.getId());
        assertTopicUnlocked(userId, topic.getId());

        Instant now = Instant.now();
        UserSubtopicProgress usp = subtopicProgressRepository
                .findByUserIdAndSubtopicId(userId, subtopicId)
                .orElseGet(() -> {
                    UserSubtopicProgress created = new UserSubtopicProgress();
                    created.setUserId(userId);
                    created.setSubtopic(subtopic);
                    return created;
                });
        usp.setCompleted(completed);
        usp.setCompletedAt(completed ? now : null);
        subtopicProgressRepository.saveAndFlush(usp);

        List<Subtopic> activeSubtopics = domainCatalogService.getActiveSubtopicsForTopic(topic.getId());
        Map<UUID, UserSubtopicProgress> uspBySubtopic = loadSubtopicProgressMap(
                userId,
                activeSubtopics.stream().map(Subtopic::getId).toList()
        );

        int completedCount = 0;
        for (Subtopic s : activeSubtopics) {
            UserSubtopicProgress p = uspBySubtopic.get(s.getId());
            if (p != null && p.isCompleted()) {
                completedCount++;
            }
        }
        int totalCount = activeSubtopics.size();

        UserTopicProgress utp = topicProgressRepository
                .findByUserIdAndTopicId(userId, topic.getId())
                .orElseGet(() -> {
                    UserTopicProgress created = new UserTopicProgress();
                    created.setUserId(userId);
                    created.setTopic(topic);
                    return created;
                });

        if (totalCount > 0 && completedCount == totalCount) {
            utp.setStatus(UserTopicProgress.STATUS_COMPLETED);
            utp.setCompletionSource(UserTopicProgress.SOURCE_AUTO_SUBTOPICS);
            if (utp.getCompletedAt() == null) {
                utp.setCompletedAt(now);
            }
        } else if (completedCount > 0) {
            utp.setStatus(UserTopicProgress.STATUS_IN_PROGRESS);
            utp.setCompletionSource(null);
            utp.setCompletedAt(null);
        } else {
            utp.setStatus(UserTopicProgress.STATUS_NOT_STARTED);
            utp.setCompletionSource(null);
            utp.setCompletedAt(null);
        }
        utp = topicProgressRepository.saveAndFlush(utp);

        readinessCacheService.evict(userId);
        ReadinessSummaryDto readiness = computeAndCacheReadiness(userId);

        return new SubtopicToggleResponse(
                subtopicId,
                usp.isCompleted(),
                topic.getId(),
                utp.getStatus(),
                utp.getCompletionSource(),
                completedCount,
                totalCount,
                readiness
        );
    }

    @Transactional
    public TopicToggleResponse toggleTopic(UUID userId, UUID topicId, boolean completed, String notes) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);

        assertTopicInEnrolledDomains(userId, topicId);
        assertTopicUnlocked(userId, topicId);

        Instant now = Instant.now();
        List<Subtopic> activeSubtopics = domainCatalogService.getActiveSubtopicsForTopic(topicId);
        Map<UUID, UserSubtopicProgress> existingMap = loadSubtopicProgressMap(
                userId,
                activeSubtopics.stream().map(Subtopic::getId).toList()
        );

        List<UUID> affectedIds = new ArrayList<>(activeSubtopics.size());
        for (Subtopic s : activeSubtopics) {
            UserSubtopicProgress usp = existingMap.getOrDefault(s.getId(), new UserSubtopicProgress());
            usp.setUserId(userId);
            usp.setSubtopic(s);
            usp.setCompleted(completed);
            usp.setCompletedAt(completed ? now : null);
            subtopicProgressRepository.save(usp);
            affectedIds.add(s.getId());
        }
        subtopicProgressRepository.flush();

        UserTopicProgress utp = topicProgressRepository
                .findByUserIdAndTopicId(userId, topicId)
                .orElseGet(() -> {
                    UserTopicProgress created = new UserTopicProgress();
                    created.setUserId(userId);
                    created.setTopic(topic);
                    return created;
                });

        if (completed) {
            utp.setStatus(UserTopicProgress.STATUS_COMPLETED);
            utp.setCompletionSource(UserTopicProgress.SOURCE_MANUAL_TOPIC);
            utp.setCompletedAt(now);
        } else {
            utp.setStatus(UserTopicProgress.STATUS_NOT_STARTED);
            utp.setCompletionSource(null);
            utp.setCompletedAt(null);
        }
        if (notes != null) {
            utp.setNotes(notes);
        }
        utp = topicProgressRepository.saveAndFlush(utp);

        readinessCacheService.evict(userId);
        ReadinessSummaryDto readiness = computeAndCacheReadiness(userId);

        return new TopicToggleResponse(
                topicId,
                utp.getStatus(),
                utp.getCompletionSource(),
                affectedIds,
                readiness
        );
    }

    @Transactional
    public TopicNotesResponse updateTopicNotes(UUID userId, UUID topicId, String notes) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        Topic topic = domainCatalogService.getActiveTopicOrThrow(topicId);
        assertTopicInEnrolledDomains(userId, topicId);

        UserTopicProgress utp = topicProgressRepository
                .findByUserIdAndTopicId(userId, topicId)
                .orElseGet(() -> {
                    UserTopicProgress created = new UserTopicProgress();
                    created.setUserId(userId);
                    created.setTopic(topic);
                    created.setStatus(UserTopicProgress.STATUS_NOT_STARTED);
                    return created;
                });
        utp.setNotes(notes);
        utp = topicProgressRepository.saveAndFlush(utp);
        return new TopicNotesResponse(topicId, utp.getNotes(), utp.getUpdatedAt());
    }

    @Transactional
    public ReadinessSummaryDto getReadinessSummary(UUID userId) {
        domainEnrollmentService.ensureMandatoryDomainsEnrolled(userId);
        Optional<ReadinessSummaryDto> cached = readinessCacheService.get(userId);
        if (cached.isPresent()) {
            return cached.get();
        }
        return computeAndCacheReadiness(userId);
    }

    @Transactional
    public void recalculateTopicCompletionForTopic(UUID topicId) {
        List<UserTopicProgress> rows = topicProgressRepository.findByTopicId(topicId);
        if (rows.isEmpty()) {
            readinessCacheService.evictAll();
            return;
        }
        List<Subtopic> activeSubtopics = domainCatalogService.getActiveSubtopicsForTopic(topicId);
        List<UUID> subIds = activeSubtopics.stream().map(Subtopic::getId).toList();
        int totalCount = activeSubtopics.size();
        Instant now = Instant.now();

        for (UserTopicProgress utp : rows) {
            Map<UUID, UserSubtopicProgress> uspMap = loadSubtopicProgressMap(utp.getUserId(), subIds);
            int completedCount = 0;
            for (UUID subId : subIds) {
                UserSubtopicProgress p = uspMap.get(subId);
                if (p != null && p.isCompleted()) {
                    completedCount++;
                }
            }
            if (totalCount > 0 && completedCount == totalCount) {
                utp.setStatus(UserTopicProgress.STATUS_COMPLETED);
                if (utp.getCompletionSource() == null) {
                    utp.setCompletionSource(UserTopicProgress.SOURCE_AUTO_SUBTOPICS);
                }
                if (utp.getCompletedAt() == null) {
                    utp.setCompletedAt(now);
                }
            } else if (completedCount > 0) {
                utp.setStatus(UserTopicProgress.STATUS_IN_PROGRESS);
                utp.setCompletionSource(null);
                utp.setCompletedAt(null);
            } else {
                utp.setStatus(UserTopicProgress.STATUS_NOT_STARTED);
                utp.setCompletionSource(null);
                utp.setCompletedAt(null);
            }
            topicProgressRepository.save(utp);
        }
        readinessCacheService.evictAll();
    }

    public void evictReadinessCache(UUID userId) {
        readinessCacheService.evict(userId);
    }

    public void evictAllReadinessCaches() {
        readinessCacheService.evictAll();
    }

    @Transactional(readOnly = true)
    public Map<UUID, UserTopicProgress> loadTopicProgressMap(UUID userId, Collection<UUID> topicIds) {
        if (topicIds == null || topicIds.isEmpty()) {
            return Map.of();
        }
        return topicProgressRepository.findByUserIdAndTopicIdIn(userId, topicIds)
                .stream()
                .collect(Collectors.toMap(utp -> utp.getTopic().getId(), utp -> utp));
    }

    @Transactional(readOnly = true)
    public Map<UUID, UserSubtopicProgress> loadSubtopicProgressMap(UUID userId, Collection<UUID> subtopicIds) {
        if (subtopicIds == null || subtopicIds.isEmpty()) {
            return Map.of();
        }
        return subtopicProgressRepository.findByUserIdAndSubtopicIdIn(userId, subtopicIds)
                .stream()
                .collect(Collectors.toMap(usp -> usp.getSubtopic().getId(), usp -> usp));
    }

    @Transactional(readOnly = true)
    public List<UserTopicProgress> findCompletedTopicProgress(UUID userId) {
        return topicProgressRepository.findByUserIdAndStatusOrderByCompletedAtDesc(
                userId,
                UserTopicProgress.STATUS_COMPLETED
        );
    }

    private ReadinessSummaryDto computeAndCacheReadiness(UUID userId) {
        List<UserDomain> enrollments = domainEnrollmentService.getActiveUserDomainEntities(userId);
        if (enrollments.isEmpty()) {
            ReadinessSummaryDto empty = new ReadinessSummaryDto(
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    0,
                    0,
                    ReadinessSummaryDto.PROGRESS_DISCLAIMER,
                    List.of()
            );
            readinessCacheService.put(userId, empty);
            return empty;
        }

        Optional<SyllabusVersion> publishedOpt = domainCatalogService.findPublishedVersion();
        if (publishedOpt.isEmpty()) {
            List<TrackReadinessDto> emptyTracks = enrollments.stream()
                    .map(ud -> new TrackReadinessDto(
                            ud.getDomain().getId(),
                            ud.getDomain().getName(),
                            ud.getDomain().getSlug(),
                            ud.getDomain().isMandatory(),
                            ud.getPriorityWeight(),
                            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                            0,
                            0
                    ))
                    .toList();
            ReadinessSummaryDto empty = new ReadinessSummaryDto(
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    0,
                    0,
                    ReadinessSummaryDto.PROGRESS_DISCLAIMER,
                    emptyTracks
            );
            readinessCacheService.put(userId, empty);
            return empty;
        }

        SyllabusVersion published = publishedOpt.get();
        List<UUID> enrolledDomainIds = enrollments.stream().map(ud -> ud.getDomain().getId()).toList();
        List<DomainTopic> mappings = domainCatalogService.getActiveDomainTopicsForDomains(
                enrolledDomainIds,
                published.getId()
        );

        Map<UUID, List<Topic>> topicsByDomain = new LinkedHashMap<>();
        Map<UUID, Topic> uniqueTopics = new LinkedHashMap<>();
        Map<UUID, BigDecimal> maxPriorityWeightByTopic = new HashMap<>();
        Map<UUID, BigDecimal> domainPriorityByDomainId = enrollments.stream()
                .collect(Collectors.toMap(ud -> ud.getDomain().getId(), UserDomain::getPriorityWeight));

        for (DomainTopic dt : mappings) {
            UUID domainId = dt.getDomain().getId();
            Topic topic = dt.getTopic();
            topicsByDomain.computeIfAbsent(domainId, k -> new ArrayList<>());
            // Guard against duplicate topic entries inside same track map
            if (topicsByDomain.get(domainId).stream().noneMatch(t -> t.getId().equals(topic.getId()))) {
                topicsByDomain.get(domainId).add(topic);
            }
            uniqueTopics.putIfAbsent(topic.getId(), topic);

            BigDecimal domainPriority = domainPriorityByDomainId.getOrDefault(domainId, BigDecimal.ONE);
            maxPriorityWeightByTopic.merge(topic.getId(), domainPriority, BigDecimal::max);
        }

        List<UUID> uniqueTopicIds = new ArrayList<>(uniqueTopics.keySet());
        Map<UUID, List<Subtopic>> subtopicsByTopic = domainCatalogService.getActiveSubtopicsByTopicIds(uniqueTopicIds);
        List<UUID> allSubtopicIds = subtopicsByTopic.values().stream()
                .flatMap(List::stream)
                .map(Subtopic::getId)
                .toList();

        Map<UUID, UserTopicProgress> topicProgressMap = loadTopicProgressMap(userId, uniqueTopicIds);
        Map<UUID, UserSubtopicProgress> subtopicProgressMap = loadSubtopicProgressMap(userId, allSubtopicIds);

        Map<UUID, BigDecimal> earnedWeightByTopic = new HashMap<>();
        Map<UUID, Boolean> completedByTopic = new HashMap<>();

        for (Topic topic : uniqueTopics.values()) {
            List<Subtopic> subs = subtopicsByTopic.getOrDefault(topic.getId(), List.of());
            UserTopicProgress utp = topicProgressMap.get(topic.getId());
            boolean topicCompleted = utp != null && UserTopicProgress.STATUS_COMPLETED.equals(utp.getStatus());
            completedByTopic.put(topic.getId(), topicCompleted);

            BigDecimal fraction;
            if (!subs.isEmpty()) {
                long doneSubs = subs.stream()
                        .filter(s -> {
                            UserSubtopicProgress p = subtopicProgressMap.get(s.getId());
                            return p != null && p.isCompleted();
                        })
                        .count();
                fraction = BigDecimal.valueOf(doneSubs)
                        .divide(BigDecimal.valueOf(subs.size()), CALC_SCALE, RoundingMode.HALF_UP);
            } else {
                fraction = topicCompleted ? BigDecimal.ONE : BigDecimal.ZERO;
            }
            earnedWeightByTopic.put(topic.getId(), topic.getWeight().multiply(fraction));
        }

        List<TrackReadinessDto> trackDtos = new ArrayList<>(enrollments.size());
        for (UserDomain ud : enrollments) {
            List<Topic> trackTopics = topicsByDomain.getOrDefault(ud.getDomain().getId(), List.of());
            BigDecimal totalWeight = BigDecimal.ZERO;
            BigDecimal completedWeight = BigDecimal.ZERO;
            int completedTopics = 0;

            for (Topic t : trackTopics) {
                totalWeight = totalWeight.add(t.getWeight());
                completedWeight = completedWeight.add(earnedWeightByTopic.getOrDefault(t.getId(), BigDecimal.ZERO));
                if (Boolean.TRUE.equals(completedByTopic.get(t.getId()))) {
                    completedTopics++;
                }
            }

            BigDecimal trackPercent = computePercent(completedWeight, totalWeight);
            trackDtos.add(new TrackReadinessDto(
                    ud.getDomain().getId(),
                    ud.getDomain().getName(),
                    ud.getDomain().getSlug(),
                    ud.getDomain().isMandatory(),
                    ud.getPriorityWeight(),
                    trackPercent,
                    completedWeight.setScale(2, RoundingMode.HALF_UP),
                    totalWeight.setScale(2, RoundingMode.HALF_UP),
                    completedTopics,
                    trackTopics.size()
            ));
        }

        BigDecimal totalUniqueWeight = BigDecimal.ZERO;
        BigDecimal completedUniqueWeight = BigDecimal.ZERO;
        int completedUniqueTopics = 0;

        for (Topic topic : uniqueTopics.values()) {
            BigDecimal alpha = maxPriorityWeightByTopic.getOrDefault(topic.getId(), BigDecimal.ONE);
            totalUniqueWeight = totalUniqueWeight.add(alpha.multiply(topic.getWeight()));
            completedUniqueWeight = completedUniqueWeight.add(
                    alpha.multiply(earnedWeightByTopic.getOrDefault(topic.getId(), BigDecimal.ZERO))
            );
            if (Boolean.TRUE.equals(completedByTopic.get(topic.getId()))) {
                completedUniqueTopics++;
            }
        }

        ReadinessSummaryDto summary = new ReadinessSummaryDto(
                computePercent(completedUniqueWeight, totalUniqueWeight),
                totalUniqueWeight.setScale(2, RoundingMode.HALF_UP),
                completedUniqueWeight.setScale(2, RoundingMode.HALF_UP),
                uniqueTopics.size(),
                completedUniqueTopics,
                ReadinessSummaryDto.PROGRESS_DISCLAIMER,
                trackDtos
        );
        readinessCacheService.put(userId, summary);
        return summary;
    }

    private BigDecimal computePercent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal pct = numerator
                .multiply(ONE_HUNDRED)
                .divide(denominator, 2, RoundingMode.HALF_UP);
        if (pct.compareTo(ONE_HUNDRED) > 0) {
            return ONE_HUNDRED.setScale(2, RoundingMode.HALF_UP);
        }
        if (pct.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return pct;
    }

    private void assertTopicInEnrolledDomains(UUID userId, UUID topicId) {
        List<UserDomain> enrollments = domainEnrollmentService.getActiveUserDomainEntities(userId);
        List<UUID> domainIds = enrollments.stream().map(ud -> ud.getDomain().getId()).toList();
        Optional<SyllabusVersion> publishedOpt = domainCatalogService.findPublishedVersion();
        if (publishedOpt.isEmpty() || domainIds.isEmpty()) {
            throw new ForbiddenException("TOPIC_NOT_IN_ENROLLED_TRACKS", "No active published syllabus for your tracks");
        }
        Set<UUID> enrolledTopicIds = new HashSet<>();
        for (DomainTopic dt : domainCatalogService.getActiveDomainTopicsForDomains(domainIds, publishedOpt.get().getId())) {
            enrolledTopicIds.add(dt.getTopic().getId());
        }
        if (!enrolledTopicIds.contains(topicId)) {
            throw new ForbiddenException(
                    "DOMAIN_NOT_ENROLLED",
                    "Enroll in a domain containing this topic before updating progress"
            );
        }
    }

    private void assertTopicUnlocked(UUID userId, UUID topicId) {
        List<TopicPrerequisite> prereqs = domainCatalogService.getActivePrerequisitesForTopic(topicId);
        if (prereqs.isEmpty()) {
            return;
        }
        List<UUID> prereqIds = prereqs.stream()
                .map(tp -> tp.getPrerequisiteTopic().getId())
                .toList();
        Map<UUID, UserTopicProgress> prereqProgress = loadTopicProgressMap(userId, prereqIds);

        List<String> blockingTitles = new ArrayList<>();
        for (TopicPrerequisite tp : prereqs) {
            Topic req = tp.getPrerequisiteTopic();
            UserTopicProgress utp = prereqProgress.get(req.getId());
            if (utp == null || !UserTopicProgress.STATUS_COMPLETED.equals(utp.getStatus())) {
                blockingTitles.add(req.getTitle());
            }
        }
        if (!blockingTitles.isEmpty()) {
            throw new ConflictException(
                    "TOPIC_LOCKED",
                    "Topic is locked until all prerequisites are completed: " + String.join(", ", blockingTitles)
            );
        }
    }
}
