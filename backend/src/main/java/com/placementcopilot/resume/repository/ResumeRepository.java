package com.placementcopilot.resume.repository;

import com.placementcopilot.resume.entity.Resume;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    List<Resume> findByUserIdOrderByPrimaryDescCreatedAtDesc(UUID userId);

    Optional<Resume> findByIdAndUserId(UUID id, UUID userId);

    Optional<Resume> findFirstByUserIdAndIdNotOrderByCreatedAtDesc(UUID userId, UUID excludedId);

    long countByUserId(UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Resume r SET r.primary = FALSE WHERE r.userId = :userId AND r.primary = TRUE")
    int clearPrimaryForUser(@Param("userId") UUID userId);
}
