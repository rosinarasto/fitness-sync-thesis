package io.github.rosinarasto.sync.core.jpa.entity;

import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import jakarta.persistence.*;
import org.hibernate.annotations.DiscriminatorFormula;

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
@DiscriminatorFormula("task_type")
public abstract class SyncTaskStatusBaseEntity {

    @EmbeddedId
    private SyncTaskStatusId id;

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
        this.id = new SyncTaskStatusId(athleteId, taskType);
    }

    public Long getAthleteId() {
        return id == null ? null : id.getAthleteId();
    }

    public SyncTaskType getTaskType() {
        return id == null ? null : id.getTaskType();
    }

    protected void setAthleteId(Long athleteId) {
        this.id = new SyncTaskStatusId(athleteId, getTaskType());
    }

    protected void setTaskType(SyncTaskType taskType) {
        this.id = new SyncTaskStatusId(getAthleteId(), taskType);
    }

    public SyncTaskStatusId getId() {
        return id;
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
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{" +
                "athleteId='" + getAthleteId() + '\'' +
                ", taskType=" + getTaskType() +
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
