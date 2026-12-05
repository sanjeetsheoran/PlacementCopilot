package com.placementcopilot.productivity.repository;

import com.placementcopilot.productivity.entity.StudySession;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudySessionRepository extends JpaRepository<StudySession, UUID> {

    @Query("""
            SELECT s FROM StudySession s
            LEFT JOIN FETCH s.domain d
            LEFT JOIN FETCH s.topic t
            LEFT JOIN FETCH s.subtopic sub
            WHERE s.userId = :userId AND s.status = :status
            ORDER BY s.startedAt DESC
            """)
    Optional<StudySession> findFirstByUserIdAndStatusWithRelations(
            @Param("userId") UUID userId,
            @Param("status") String status
    );

    @Query("""
            SELECT s FROM StudySession s
            LEFT JOIN FETCH s.domain d
            LEFT JOIN FETCH s.topic t
            LEFT JOIN FETCH s.subtopic sub
            WHERE s.id = :id AND s.userId = :userId
            """)
    Optional<StudySession> findByIdAndUserIdWithRelations(
            @Param("id") UUID id,
            @Param("userId") UUID userId
    );

    @Query(
            value = """
                    SELECT s FROM StudySession s
                    LEFT JOIN FETCH s.domain d
                    LEFT JOIN FETCH s.topic t
                    LEFT JOIN FETCH s.subtopic sub
                    WHERE s.userId = :userId
                      AND s.sessionDate >= :fromDate
                      AND s.sessionDate <= :toDate
                    ORDER BY s.sessionDate DESC, s.startedAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(s) FROM StudySession s
                    WHERE s.userId = :userId
                      AND s.sessionDate >= :fromDate
                      AND s.sessionDate <= :toDate
                    """
    )
    Page<StudySession> findByUserIdAndDateRange(
            @Param("userId") UUID userId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(s.durationMinutes), 0)
            FROM StudySession s
            WHERE s.userId = :userId AND s.sessionDate = :sessionDate AND s.status = 'COMPLETED'
            """)
    long sumCompletedMinutesByUserIdAndDate(
            @Param("userId") UUID userId,
            @Param("sessionDate") LocalDate sessionDate
    );
}
