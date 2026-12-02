package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.DomainTopic;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DomainTopicRepository extends JpaRepository<DomainTopic, UUID> {

    @Query("""
            SELECT dt FROM DomainTopic dt
            JOIN FETCH dt.topic t
            WHERE dt.domain.id = :domainId
              AND dt.syllabusVersion.id = :versionId
              AND t.active = TRUE
            ORDER BY dt.displayOrder ASC, t.title ASC
            """)
    List<DomainTopic> findActiveByDomainAndVersion(
            @Param("domainId") UUID domainId,
            @Param("versionId") UUID versionId
    );

    @Query("""
            SELECT dt FROM DomainTopic dt
            JOIN FETCH dt.domain d
            JOIN FETCH dt.topic t
            WHERE dt.syllabusVersion.id = :versionId
            ORDER BY d.displayOrder ASC, dt.displayOrder ASC
            """)
    List<DomainTopic> findAllByVersionWithDomainAndTopic(@Param("versionId") UUID versionId);

    @Query("""
            SELECT dt FROM DomainTopic dt
            JOIN FETCH dt.domain d
            JOIN FETCH dt.topic t
            WHERE dt.domain.id = :domainId AND dt.syllabusVersion.id = :versionId
            ORDER BY dt.displayOrder ASC
            """)
    List<DomainTopic> findByDomainAndVersionWithTopic(
            @Param("domainId") UUID domainId,
            @Param("versionId") UUID versionId
    );

    @Query("""
            SELECT dt FROM DomainTopic dt
            JOIN FETCH dt.domain d
            JOIN FETCH dt.topic t
            WHERE dt.domain.id IN :domainIds
              AND dt.syllabusVersion.id = :versionId
              AND d.active = TRUE
              AND t.active = TRUE
            ORDER BY d.displayOrder ASC, dt.displayOrder ASC
            """)
    List<DomainTopic> findActiveByDomainsAndVersion(
            @Param("domainIds") List<UUID> domainIds,
            @Param("versionId") UUID versionId
    );

    @Modifying
    @Query("DELETE FROM DomainTopic dt WHERE dt.domain.id = :domainId AND dt.syllabusVersion.id = :versionId")
    int deleteByDomainAndVersion(@Param("domainId") UUID domainId, @Param("versionId") UUID versionId);
}
