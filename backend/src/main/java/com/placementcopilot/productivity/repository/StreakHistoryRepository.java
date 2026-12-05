package com.placementcopilot.productivity.repository;

import com.placementcopilot.productivity.entity.StreakHistory;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StreakHistoryRepository extends JpaRepository<StreakHistory, UUID> {

    Optional<StreakHistory> findByUserIdAndActivityDate(UUID userId, LocalDate activityDate);

    List<StreakHistory> findByUserIdOrderByActivityDateAsc(UUID userId);

    List<StreakHistory> findByUserIdAndActivityDateBetweenOrderByActivityDateAsc(
            UUID userId,
            LocalDate fromDate,
            LocalDate toDate
    );
}
