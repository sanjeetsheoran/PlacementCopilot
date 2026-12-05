package com.placementcopilot.application.repository;

import com.placementcopilot.application.entity.JobApplication;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {

    @Query("""
            SELECT a FROM JobApplication a
            LEFT JOIN FETCH a.domain
            LEFT JOIN FETCH a.resume
            WHERE a.id = :id AND a.userId = :userId
            """)
    Optional<JobApplication> findByIdAndUserIdWithRelations(
            @Param("id") UUID id,
            @Param("userId") UUID userId
    );

    @Query("""
            SELECT a FROM JobApplication a
            LEFT JOIN FETCH a.domain
            LEFT JOIN FETCH a.resume
            WHERE a.userId = :userId
            ORDER BY a.stage ASC, a.displayOrder ASC, a.updatedAt DESC
            """)
    List<JobApplication> findAllByUserIdWithRelations(@Param("userId") UUID userId);

    List<JobApplication> findByUserIdAndCreatedAtGreaterThanEqual(UUID userId, Instant since);
}
