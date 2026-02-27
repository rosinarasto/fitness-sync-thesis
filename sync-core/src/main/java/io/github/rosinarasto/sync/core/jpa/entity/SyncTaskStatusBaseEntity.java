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
    @Column(name = "subject_id")
    private String subjectId;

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

    protected int manualBoost = 0;

    protected int consecutiveFailures = 0;

    protected String lastError;

    protected SyncTaskStatusBaseEntity() {
    }

    protected SyncTaskStatusBaseEntity(String subjectId, SyncTaskType taskType) {
        this.subjectId = subjectId;
        this.taskType = taskType;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public SyncTaskType getTaskType() {
        return taskType;
    }

    protected void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    protected void setTaskType(SyncTaskType taskType) {
        this.taskType = taskType;
    }

    public SyncTaskStatusId getId() {
        return new SyncTaskStatusId(subjectId, taskType);
    }

    public Instant getLastAttemptAt() {
        return lastAttemptAt;
    }

    public Instant getLastSuccessAt() {
        return lastSuccessAt;
    }

    public int getManualBoost() {
        return manualBoost;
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

    public void setManualBoost(int manualBoost) {
        this.manualBoost = manualBoost;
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
        if (o == null || getClass() != o.getClass()) return false;
        SyncTaskStatusBaseEntity that = (SyncTaskStatusBaseEntity) o;
        return manualBoost == that.manualBoost
                && consecutiveFailures == that.consecutiveFailures
                && Objects.equals(subjectId, that.subjectId)
                && taskType == that.taskType
                && Objects.equals(blockedUntil, that.blockedUntil)
                && Objects.equals(lastAttemptAt, that.lastAttemptAt)
                && Objects.equals(lastSuccessAt, that.lastSuccessAt)
                && Objects.equals(lastError, that.lastError);
    }

    @Override
    public int hashCode() {
        return Objects.hash(subjectId, taskType, taskState, manualBoost, blockedUntil, lastAttemptAt,
                lastSuccessAt, consecutiveFailures, lastError);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{" +
                "subjectId='" + subjectId + '\'' +
                ", taskType=" + taskType +
                ", taskState=" + taskState +
                ", blockedUntil=" + blockedUntil +
                ", lastAttemptAt=" + lastAttemptAt +
                ", lastSuccessAt=" + lastSuccessAt +
                ", manualBoost=" + manualBoost +
                ", consecutiveFailures=" + consecutiveFailures +
                ", lastError='" + lastError + '\'' +
                '}';
    }
}
