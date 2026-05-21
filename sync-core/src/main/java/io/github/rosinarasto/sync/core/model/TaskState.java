package io.github.rosinarasto.sync.core.model;


/**
 * Execution state of a sync task.
 *
 * <p>This value represents the current lifecycle status of a task (e.g. whether it is eligible
 * for scheduling/execution) and is intended to be persisted as a string value.
 */

public enum TaskState {
    /**
     * The task is active and may be scheduled/executed.
     */
    ACTIVE,

    /**
     * The task has failed in a non-recoverable way and should not be retried automatically.
     */
    PERMANENTLY_FAILED
}
