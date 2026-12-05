package com.placementcopilot.productivity.entity;

import com.placementcopilot.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "streak_history")
public class StreakHistory extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "minutes_studied", nullable = false)
    private Integer minutesStudied = 0;

    @Column(name = "goals_completed", nullable = false)
    private Integer goalsCompleted = 0;

    @Column(name = "streak_count", nullable = false)
    private Integer streakCount = 0;

    @Column(name = "streak_qualified", nullable = false)
    private boolean streakQualified = false;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public LocalDate getActivityDate() {
        return activityDate;
    }

    public void setActivityDate(LocalDate activityDate) {
        this.activityDate = activityDate;
    }

    public Integer getMinutesStudied() {
        return minutesStudied;
    }

    public void setMinutesStudied(Integer minutesStudied) {
        this.minutesStudied = minutesStudied;
    }

    public Integer getGoalsCompleted() {
        return goalsCompleted;
    }

    public void setGoalsCompleted(Integer goalsCompleted) {
        this.goalsCompleted = goalsCompleted;
    }

    public Integer getStreakCount() {
        return streakCount;
    }

    public void setStreakCount(Integer streakCount) {
        this.streakCount = streakCount;
    }

    public boolean isStreakQualified() {
        return streakQualified;
    }

    public void setStreakQualified(boolean streakQualified) {
        this.streakQualified = streakQualified;
    }
}
