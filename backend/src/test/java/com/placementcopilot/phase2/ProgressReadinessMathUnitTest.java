package com.placementcopilot.phase2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.DomainTopic;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.SyllabusVersion;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.entity.UserDomain;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.entity.UserSubtopicProgress;
import com.placementcopilot.progress.entity.UserTopicProgress;
import com.placementcopilot.progress.repository.UserSubtopicProgressRepository;
import com.placementcopilot.progress.repository.UserTopicProgressRepository;
import com.placementcopilot.progress.service.InMemoryReadinessCacheService;
import com.placementcopilot.progress.service.ProgressService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProgressReadinessMathUnitTest {

    @Mock private DomainCatalogService domainCatalogService;
    @Mock private DomainEnrollmentService domainEnrollmentService;
    @Mock private UserTopicProgressRepository topicProgressRepository;
    @Mock private UserSubtopicProgressRepository subtopicProgressRepository;

    private ProgressService progressService;

    @BeforeEach
    void setUp() {
        progressService = new ProgressService(
                domainCatalogService,
                domainEnrollmentService,
                topicProgressRepository,
                subtopicProgressRepository,
                new InMemoryReadinessCacheService()
        );
    }

    @Test
    void overallReadinessShouldDeduplicateSharedTopicsAndApplyMaxPriorityWeight() {
        UUID userId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();

        SyllabusVersion version = new SyllabusVersion();
        version.setId(versionId);
        version.setStatus(SyllabusVersion.STATUS_PUBLISHED);

        Domain common = new Domain();
        common.setId(UUID.randomUUID());
        common.setSlug("common-foundation");
        common.setName("Common Foundation");
        common.setMandatory(true);
        common.setDefaultReadinessWeight(new BigDecimal("1.00"));

        Domain java = new Domain();
        java.setId(UUID.randomUUID());
        java.setSlug("java-backend");
        java.setName("Java Backend Development");
        java.setMandatory(false);
        java.setDefaultReadinessWeight(new BigDecimal("1.25"));

        UserDomain udCommon = new UserDomain();
        udCommon.setUserId(userId);
        udCommon.setDomain(common);
        udCommon.setPriorityWeight(new BigDecimal("1.00"));

        UserDomain udJava = new UserDomain();
        udJava.setUserId(userId);
        udJava.setDomain(java);
        udJava.setPriorityWeight(new BigDecimal("1.25"));

        // Shared topic T1 (weight 10) in both Common Foundation and Java Backend, 2 subtopics (1 completed = 50%)
        Topic t1 = new Topic();
        t1.setId(UUID.randomUUID());
        t1.setSlug("sql");
        t1.setTitle("SQL");
        t1.setWeight(new BigDecimal("10.00"));

        // Track-only topic T2 (weight 10) in Java Backend, 2 subtopics (0 completed = 0%, e.g. locked)
        Topic t2 = new Topic();
        t2.setId(UUID.randomUUID());
        t2.setSlug("spring");
        t2.setTitle("Spring");
        t2.setWeight(new BigDecimal("10.00"));

        Subtopic s1a = new Subtopic();
        s1a.setId(UUID.randomUUID());
        s1a.setTopic(t1);
        Subtopic s1b = new Subtopic();
        s1b.setId(UUID.randomUUID());
        s1b.setTopic(t1);
        Subtopic s2a = new Subtopic();
        s2a.setId(UUID.randomUUID());
        s2a.setTopic(t2);
        Subtopic s2b = new Subtopic();
        s2b.setId(UUID.randomUUID());
        s2b.setTopic(t2);

        DomainTopic dt1Common = new DomainTopic();
        dt1Common.setDomain(common);
        dt1Common.setTopic(t1);
        dt1Common.setSyllabusVersion(version);

        DomainTopic dt1Java = new DomainTopic();
        dt1Java.setDomain(java);
        dt1Java.setTopic(t1);
        dt1Java.setSyllabusVersion(version);

        DomainTopic dt2Java = new DomainTopic();
        dt2Java.setDomain(java);
        dt2Java.setTopic(t2);
        dt2Java.setSyllabusVersion(version);

        UserSubtopicProgress usp1a = new UserSubtopicProgress();
        usp1a.setUserId(userId);
        usp1a.setSubtopic(s1a);
        usp1a.setCompleted(true);

        UserTopicProgress utp1 = new UserTopicProgress();
        utp1.setUserId(userId);
        utp1.setTopic(t1);
        utp1.setStatus(UserTopicProgress.STATUS_IN_PROGRESS);

        when(domainEnrollmentService.getActiveUserDomainEntities(userId)).thenReturn(List.of(udCommon, udJava));
        when(domainCatalogService.findPublishedVersion()).thenReturn(Optional.of(version));
        when(domainCatalogService.getActiveDomainTopicsForDomains(any(), eq(versionId)))
                .thenReturn(List.of(dt1Common, dt1Java, dt2Java));
        when(domainCatalogService.getActiveSubtopicsByTopicIds(any()))
                .thenReturn(Map.of(t1.getId(), List.of(s1a, s1b), t2.getId(), List.of(s2a, s2b)));
        when(topicProgressRepository.findByUserIdAndTopicIdIn(eq(userId), any())).thenReturn(List.of(utp1));
        when(subtopicProgressRepository.findByUserIdAndSubtopicIdIn(eq(userId), any())).thenReturn(List.of(usp1a));

        ReadinessSummaryDto summary = progressService.getReadinessSummary(userId);

        // Common Foundation: T1 only -> 5 / 10 = 50.00%
        assertThat(summary.tracks().get(0).readinessPercent()).isEqualByComparingTo("50.00");
        // Java Backend: T1 (5 earned) + T2 (0 earned, locked included in denominator) -> 5 / 20 = 25.00%
        assertThat(summary.tracks().get(1).readinessPercent()).isEqualByComparingTo("25.00");
        // Overall deduplicated: T1 counted ONCE with alpha = max(1.00, 1.25) = 1.25 -> 12.50, earned = 6.25
        // T2 with alpha = 1.25 -> 12.50, earned = 0
        // Total unique weight = 25.00, completed unique weight = 6.25 -> 25.00% (NOT double-counted!)
        assertThat(summary.uniqueTopicsCount()).isEqualTo(2);
        assertThat(summary.totalUniqueWeight()).isEqualByComparingTo("25.00");
        assertThat(summary.completedUniqueWeight()).isEqualByComparingTo("6.25");
        assertThat(summary.overallReadinessPercent()).isEqualByComparingTo("25.00");
    }

    @Test
    void emptyDomainsAndNoPublishedSyllabusShouldReturnZeroWithoutDivisionByZero() {
        UUID userId = UUID.randomUUID();
        Domain common = new Domain();
        common.setId(UUID.randomUUID());
        common.setSlug("common-foundation");
        common.setName("Common Foundation");
        common.setMandatory(true);
        common.setDefaultReadinessWeight(new BigDecimal("1.00"));

        UserDomain udCommon = new UserDomain();
        udCommon.setUserId(userId);
        udCommon.setDomain(common);
        udCommon.setPriorityWeight(new BigDecimal("1.00"));

        when(domainEnrollmentService.getActiveUserDomainEntities(userId)).thenReturn(List.of(udCommon));
        when(domainCatalogService.findPublishedVersion()).thenReturn(Optional.empty());

        ReadinessSummaryDto noSyllabus = progressService.getReadinessSummary(userId);
        assertThat(noSyllabus.overallReadinessPercent()).isEqualByComparingTo("0.00");
        assertThat(noSyllabus.tracks()).hasSize(1);
        assertThat(noSyllabus.tracks().get(0).readinessPercent()).isEqualByComparingTo("0.00");

        // Now test published syllabus that maps 0 topics to this domain
        UUID userId2 = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        SyllabusVersion version = new SyllabusVersion();
        version.setId(versionId);
        version.setStatus(SyllabusVersion.STATUS_PUBLISHED);

        when(domainEnrollmentService.getActiveUserDomainEntities(userId2)).thenReturn(List.of(udCommon));
        when(domainCatalogService.findPublishedVersion()).thenReturn(Optional.of(version));
        when(domainCatalogService.getActiveDomainTopicsForDomains(any(), eq(versionId))).thenReturn(List.of());
        when(domainCatalogService.getActiveSubtopicsByTopicIds(any())).thenReturn(Map.of());

        ReadinessSummaryDto emptyDomain = progressService.getReadinessSummary(userId2);
        assertThat(emptyDomain.overallReadinessPercent()).isEqualByComparingTo("0.00");
        assertThat(emptyDomain.totalUniqueWeight()).isEqualByComparingTo("0.00");
        assertThat(emptyDomain.tracks().get(0).readinessPercent()).isEqualByComparingTo("0.00");
    }

    @Test
    void equalSubtopicWeightingShouldScaleWithThreeSubtopicsAndThreeSharedDomains() {
        UUID userId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();

        SyllabusVersion version = new SyllabusVersion();
        version.setId(versionId);
        version.setStatus(SyllabusVersion.STATUS_PUBLISHED);

        Domain d1 = new Domain();
        d1.setId(UUID.randomUUID());
        d1.setName("Common Foundation");
        d1.setSlug("cf");
        d1.setMandatory(true);

        Domain d2 = new Domain();
        d2.setId(UUID.randomUUID());
        d2.setName("Java Backend");
        d2.setSlug("java");

        Domain d3 = new Domain();
        d3.setId(UUID.randomUUID());
        d3.setName("Cloud & DevOps");
        d3.setSlug("cloud");

        UserDomain ud1 = new UserDomain();
        ud1.setUserId(userId);
        ud1.setDomain(d1);
        ud1.setPriorityWeight(new BigDecimal("1.00"));

        UserDomain ud2 = new UserDomain();
        ud2.setUserId(userId);
        ud2.setDomain(d2);
        ud2.setPriorityWeight(new BigDecimal("1.20"));

        UserDomain ud3 = new UserDomain();
        ud3.setUserId(userId);
        ud3.setDomain(d3);
        ud3.setPriorityWeight(new BigDecimal("1.50"));

        Topic shared = new Topic();
        shared.setId(UUID.randomUUID());
        shared.setSlug("http");
        shared.setTitle("Computer Networks & HTTP");
        shared.setWeight(new BigDecimal("9.00"));

        Subtopic s1 = new Subtopic();
        s1.setId(UUID.randomUUID());
        s1.setTopic(shared);
        Subtopic s2 = new Subtopic();
        s2.setId(UUID.randomUUID());
        s2.setTopic(shared);
        Subtopic s3 = new Subtopic();
        s3.setId(UUID.randomUUID());
        s3.setTopic(shared);

        DomainTopic dt1 = new DomainTopic();
        dt1.setDomain(d1);
        dt1.setTopic(shared);
        dt1.setSyllabusVersion(version);

        DomainTopic dt2 = new DomainTopic();
        dt2.setDomain(d2);
        dt2.setTopic(shared);
        dt2.setSyllabusVersion(version);

        DomainTopic dt3 = new DomainTopic();
        dt3.setDomain(d3);
        dt3.setTopic(shared);
        dt3.setSyllabusVersion(version);

        UserSubtopicProgress usp1 = new UserSubtopicProgress();
        usp1.setUserId(userId);
        usp1.setSubtopic(s1);
        usp1.setCompleted(true);

        when(domainEnrollmentService.getActiveUserDomainEntities(userId)).thenReturn(List.of(ud1, ud2, ud3));
        when(domainCatalogService.findPublishedVersion()).thenReturn(Optional.of(version));
        when(domainCatalogService.getActiveDomainTopicsForDomains(any(), eq(versionId)))
                .thenReturn(List.of(dt1, dt2, dt3));
        when(domainCatalogService.getActiveSubtopicsByTopicIds(any()))
                .thenReturn(Map.of(shared.getId(), List.of(s1, s2, s3)));
        when(topicProgressRepository.findByUserIdAndTopicIdIn(eq(userId), any())).thenReturn(List.of());
        when(subtopicProgressRepository.findByUserIdAndSubtopicIdIn(eq(userId), any())).thenReturn(List.of(usp1));

        ReadinessSummaryDto summary = progressService.getReadinessSummary(userId);

        // 1 of 3 subtopics of weight 9.00 -> 3.00 earned -> 33.33% in each track
        assertThat(summary.tracks().get(0).readinessPercent()).isEqualByComparingTo("33.33");
        assertThat(summary.tracks().get(1).readinessPercent()).isEqualByComparingTo("33.33");
        assertThat(summary.tracks().get(2).readinessPercent()).isEqualByComparingTo("33.33");
        // Overall deduplicated: shared counted ONCE with alpha = max(1.00, 1.20, 1.50) = 1.50
        // totalUniqueWeight = 9.00 * 1.50 = 13.50, completedUniqueWeight = 3.00 * 1.50 = 4.50 -> 33.33%
        assertThat(summary.uniqueTopicsCount()).isEqualTo(1);
        assertThat(summary.totalUniqueWeight()).isEqualByComparingTo("13.50");
        assertThat(summary.completedUniqueWeight()).isEqualByComparingTo("4.50");
        assertThat(summary.overallReadinessPercent()).isEqualByComparingTo("33.33");
    }
}
