package io.github.rosinarasto.sync.core.api;

import io.github.rosinarasto.sync.core.model.SyncTaskType;

/**
 * Represents a single executable synchronization unit.
 * <p>
 * Implementations should be idempotent or otherwise safe to retry, as tasks may be re-queued.
 */
public interface SyncTask {

    /**
     * Returns the task type handled by this implementation.
     *
     * @return task type
     */
    SyncTaskType getTaskType();

    /**
     * Executes the task for the given subject.
     *
     * @param subjectId identifier of the subject for which the task should run
     */
    void execute(String subjectId);
}
