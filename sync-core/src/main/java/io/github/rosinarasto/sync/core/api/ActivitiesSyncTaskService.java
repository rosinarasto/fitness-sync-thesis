package io.github.rosinarasto.sync.core.api;

/**
 * Service responsible for creating and managing synchronization tasks related to subject activities.
 */
public interface ActivitiesSyncTaskService extends SyncTaskService {

    /**
     * Initializes (creates/enqueues) an activities synchronization task for the given subject.
     *
     * @param subjectId identifier of the subject to sync
     */
    void initActivitiesSyncTask(String subjectId);
}
