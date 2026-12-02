package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.SyllabusVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyllabusVersionRepository extends JpaRepository<SyllabusVersion, UUID> {
    Optional<SyllabusVersion> findFirstByStatusOrderByPublishedAtDesc(String status);

    Optional<SyllabusVersion> findByVersionCodeIgnoreCase(String versionCode);

    List<SyllabusVersion> findAllByOrderByCreatedAtDesc();
}
