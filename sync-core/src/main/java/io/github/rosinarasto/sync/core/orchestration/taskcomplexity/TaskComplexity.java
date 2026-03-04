package io.github.rosinarasto.sync.core.orchestration.taskcomplexity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;

/**
 * Calculates an estimated complexity (cost) of executing a specific task for an athlete.
 * <p>
 * The returned value is used for scheduling/prioritization decisions.
 */
public interface TaskComplexity {

    /**
     * Returns the task type this complexity calculator applies to.
     *
     * @return task type
     */
    SyncTaskType getTaskType();

    /**
     * Calculates the estimated complexity for executing the associated task type for the given athlete.
     *
     * @param athleteId identifier of the athlete
     * @return estimated complexity (higher means more expensive)
     */
    int calculate(Long athleteId);
}
