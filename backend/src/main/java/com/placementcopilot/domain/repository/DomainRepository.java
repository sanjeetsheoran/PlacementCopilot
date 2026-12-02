package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.Domain;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DomainRepository extends JpaRepository<Domain, UUID> {
    List<Domain> findAllByActiveTrueOrderByDisplayOrderAscNameAsc();

    List<Domain> findAllByOrderByDisplayOrderAscNameAsc();

    List<Domain> findAllByMandatoryTrueAndActiveTrue();

    Optional<Domain> findBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCase(String slug);

    boolean existsByNameIgnoreCase(String name);
}
