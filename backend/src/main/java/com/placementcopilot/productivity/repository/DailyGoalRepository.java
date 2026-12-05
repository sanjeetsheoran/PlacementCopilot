package com.placementcopilot.productivity.repository;

import com.placementcopilot.productivity.entity.DailyGoal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailyGoalRepository extends JpaRepository<DailyGoal, UUID> {

    @Query("""
            SELECT g FROM DailyGoal g
            LEFT JOIN FETCH g.domain d
            LEFT JOIN FETCH g.topic t
            WHERE g.userId = :userId AND g.goalDate = :goalDate
            ORDER BY g.slotType ASC, g.slotNumber ASC, g.createdAt ASC
            """)
    List<DailyGoal> findByUserIdAndGoalDateWithRelations(
            @Param("userId") UUID userId,
            @Param("goalDate") LocalDate goalDate
    );

    @Query("""
            SELECT g FROM DailyGoal g
            LEFT JOIN FETCH g.domain d
            LEFT JOIN FETCH g.topic t
            WHERE g.id = :id AND g.userId = :userId
            """)
    Optional<DailyGoal> findByIdAndUserIdWithRelations(
            @Param("id") UUID id,
            @Param("userId") UUID userId
    );

    Optional<DailyGoal> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndGoalDateAndCompletedTrue(UUID userId, LocalDate goalDate);
}
