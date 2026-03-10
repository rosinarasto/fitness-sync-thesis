package io.github.rosinarasto.sync.adapter.strava.jpa.entity;

import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Cursor state for incremental Strava activities synchronization.
 * <p>
 * Stores progress so the sync engine can perform bounded work (typically one HTTP request)
 * per task execution and resume on the next tick.
 */
@Entity
@Table(name = "strava_activities_cursor")
public class StravaActivitiesCursorEntity {

    @Id
    @Column(name = "athlete_id", nullable = false)
    private Long athleteId;

    @Enumerated(EnumType.STRING)
    @Column(name = "phase", nullable = false)
    private StravaActivitiesCursorPhase phase;

    @Column(name = "next_page", nullable = false)
    private int nextPage;

    @ElementCollection
    @CollectionTable(
            name = "strava_activities_cursor_pending_ids",
            joinColumns = @JoinColumn(name = "athlete_id", referencedColumnName = "athlete_id")
    )
    @Column(name = "activity_id", nullable = false)
    private List<Long> pendingIds;

    @Column(name = "pending_index", nullable = false)
    private int pendingIndex;

    @Column(name = "last_page", nullable = false)
    private boolean lastPage;

    @Column(name = "days", nullable = false)
    private int days;

    @Column(name = "is_update", nullable = false)
    private boolean isUpdate;

    /**
     * Tracks max activity start date seen during the run.
     */
    @Column(name = "max_start_date")
    private Instant maxStartDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StravaActivitiesCursorEntity() {
    }

    public Long getAthleteId() {
        return athleteId;
    }

    public void setAthleteId(Long athleteId) {
        this.athleteId = athleteId;
    }

    public StravaActivitiesCursorPhase getPhase() {
        return phase;
    }

    public void setPhase(StravaActivitiesCursorPhase phase) {
        this.phase = phase;
    }

    public int getNextPage() {
        return nextPage;
    }

    public void setNextPage(int nextPage) {
        this.nextPage = nextPage;
    }

    public List<Long> getPendingIds() {
        return pendingIds;
    }

    public void setPendingIds(List<Long> pendingIds) {
        this.pendingIds = pendingIds;
    }

    public int getPendingIndex() {
        return pendingIndex;
    }

    public void setPendingIndex(int pendingIndex) {
        this.pendingIndex = pendingIndex;
    }

    public boolean isLastPage() {
        return lastPage;
    }

    public void setLastPage(boolean lastPage) {
        this.lastPage = lastPage;
    }

    public int getDays() {
        return days;
    }

    public void setDays(int days) {
        this.days = days;
    }

    public boolean isUpdate() {
        return isUpdate;
    }

    public void setUpdate(boolean update) {
        isUpdate = update;
    }

    public Instant getMaxStartDate() {
        return maxStartDate;
    }

    public void setMaxStartDate(Instant maxStartDate) {
        this.maxStartDate = maxStartDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        StravaActivitiesCursorEntity that = (StravaActivitiesCursorEntity) o;
        return Objects.equals(athleteId, that.athleteId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(athleteId);
    }
}
