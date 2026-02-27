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

    private String subjectId;
    private SyncTaskType taskType;

    protected SyncTaskStatusId() {
    }

    public SyncTaskStatusId(String subjectId, SyncTaskType taskType) {
        this.subjectId = subjectId;
        this.taskType = taskType;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public SyncTaskType getTaskType() {
        return taskType;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SyncTaskStatusId that = (SyncTaskStatusId) o;
        return Objects.equals(subjectId, that.subjectId) && taskType == that.taskType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(subjectId, taskType);
    }
}
