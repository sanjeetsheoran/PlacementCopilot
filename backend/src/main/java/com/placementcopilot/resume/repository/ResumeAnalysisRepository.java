package com.placementcopilot.resume.repository;

import com.placementcopilot.resume.entity.ResumeAnalysis;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, UUID> {

    List<ResumeAnalysis> findByResumeIdAndUserIdOrderByCreatedAtDesc(UUID resumeId, UUID userId);

    @EntityGraph(attributePaths = "resume")
    List<ResumeAnalysis> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
