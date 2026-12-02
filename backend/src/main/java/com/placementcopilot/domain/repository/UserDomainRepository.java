package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.UserDomain;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserDomainRepository extends JpaRepository<UserDomain, UUID> {

    @Query("""
            SELECT ud FROM UserDomain ud
            JOIN FETCH ud.domain d
            WHERE ud.userId = :userId AND d.active = TRUE
            ORDER BY d.displayOrder ASC, d.name ASC
            """)
    List<UserDomain> findActiveByUserId(@Param("userId") UUID userId);

    List<UserDomain> findByUserId(UUID userId);

    Optional<UserDomain> findByUserIdAndDomainId(UUID userId, UUID domainId);

    boolean existsByUserIdAndDomainId(UUID userId, UUID domainId);
}
