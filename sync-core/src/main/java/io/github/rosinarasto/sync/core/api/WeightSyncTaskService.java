package io.github.rosinarasto.sync.core.api;

/**
 * Service responsible for creating and managing synchronization tasks related to subject weight.
 */
public interface WeightSyncTaskService extends SyncTaskService {

    /**
     * Initializes (creates/enqueues) a weight synchronization task for the given subject.
     *
     * @param subjectId identifier of the subject to sync
     */
    void initWeightSyncTask(String subjectId);
}
