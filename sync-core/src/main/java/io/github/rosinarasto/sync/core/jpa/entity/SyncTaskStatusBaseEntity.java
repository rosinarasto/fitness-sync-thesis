package io.github.rosinarasto.sync.core.jpa.entity;

import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.Objects;

/**
 * Base class for sync task status entities.
 *
 * <p>We use SINGLE_TABLE inheritance so every SyncTaskType can have its own entity
 * class while still persisting into the existing {@code sync_task_status} table.
 */
@Entity
@Table(name = "sync_task_status")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "task_type", discriminatorType = DiscriminatorType.STRING)
@IdClass(SyncTaskStatusId.class)
public abstract class SyncTaskStatusBaseEntity {

    @Id
    @Column(name = "athlete_id")
    private Long athleteId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", insertable = false, updatable = false)
    private SyncTaskType taskType;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_state")
    protected TaskState taskState = TaskState.ACTIVE;

    protected Instant blockedUntil;
    protected Instant lastAttemptAt;
    protected Instant lastSuccessAt;

    @Column(name = "priority_boost")
    protected int priorityBoost = 0;

    protected int consecutiveFailures = 0;

    protected String lastError;

    protected SyncTaskStatusBaseEntity() {
    }

    protected SyncTaskStatusBaseEntity(Long athleteId, SyncTaskType taskType) {
        this.athleteId = athleteId;
        this.taskType = taskType;
    }

    public Long getAthleteId() {
        return athleteId;
    }

    public SyncTaskType getTaskType() {
        return taskType;
    }

    protected void setAthleteId(Long athleteId) {
        this.athleteId = athleteId;
    }

    protected void setTaskType(SyncTaskType taskType) {
        this.taskType = taskType;
    }

    public SyncTaskStatusId getId() {
        return new SyncTaskStatusId(athleteId, taskType);
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }

    public Instant getLastSuccessAt() {
        return lastSuccessAt;
    }

    public int getPriorityBoost() {
        return priorityBoost;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    public TaskState getTaskState() {
        return taskState;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public String getLastError() {
        return lastError;
    }

    public void setTaskState(TaskState taskState) {
        this.taskState = taskState;
    }

    public void setBlockedUntil(Instant blockedUntil) {
        this.blockedUntil = blockedUntil;
    }

    public void setLastAttemptAt(Instant lastAttemptAt) {
        this.lastAttemptAt = lastAttemptAt;
    }

    public void setLastSuccessAt(Instant lastSuccessAt) {
        this.lastSuccessAt = lastSuccessAt;
    }

    public void setPriorityBoost(int priorityBoost) {
        this.priorityBoost = priorityBoost;
    }

    public void setConsecutiveFailures(int consecutiveFailures) {
        this.consecutiveFailures = consecutiveFailures;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null) return false;
        if (!(o instanceof SyncTaskStatusBaseEntity that)) return false;
        return Objects.equals(athleteId, that.athleteId) && taskType == that.taskType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(athleteId, taskType);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{" +
                "athleteId='" + athleteId + '\'' +
                ", taskType=" + taskType +
                ", taskState=" + taskState +
                ", blockedUntil=" + blockedUntil +
                ", lastAttemptAt=" + lastAttemptAt +
                ", lastSuccessAt=" + lastSuccessAt +
                ", priorityBoost=" + priorityBoost +
                ", consecutiveFailures=" + consecutiveFailures +
                ", lastError='" + lastError + '\'' +
                '}';
    }
}
