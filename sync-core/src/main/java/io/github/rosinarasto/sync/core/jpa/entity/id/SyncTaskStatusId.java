package io.github.rosinarasto.sync.core.jpa.entity.id;

import io.github.rosinarasto.sync.core.model.SyncTaskType;

import java.io.Serializable;
import java.util.Objects;

/**
 * Composite primary key for all sync task status entities.
 *
 * <p>Used via {@code @IdClass} on {@code SyncTaskStatusBaseEntity} and its subclasses.
 */
public class SyncTaskStatusId implements Serializable {

    private Long athleteId;
    private SyncTaskType taskType;

    protected SyncTaskStatusId() {
    }

    public SyncTaskStatusId(Long athleteId, SyncTaskType taskType) {
        this.athleteId = athleteId;
        this.taskType = taskType;
    }

    public Long getAthleteId() {
        return athleteId;
    }

    public SyncTaskType getTaskType() {
        return taskType;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SyncTaskStatusId that = (SyncTaskStatusId) o;
        return Objects.equals(athleteId, that.athleteId) && taskType == that.taskType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(athleteId, taskType);
    }
}
