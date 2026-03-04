package io.github.rosinarasto.sync.core.api;

import java.util.List;

/**
 * Service responsible for creating and managing synchronization tasks related to subject activities.
 */
public interface ActivitiesSyncTaskService {

    /**
     * Initializes (creates/enqueues) an activities synchronization task for the given subject.
     *
     * @param subjectId identifier of the subject to sync
     */
    void initActivitiesSyncTask(String subjectId);

    /**
     * Triggers manual activities sync for all subjects by enabling a manual boost and updating per-subject sync config.
     *
     * @param days     how many days back to sync
     * @param isUpdate whether already-known activities should be re-processed/updated
     * @return list of subject identifiers that were boosted
     */
    List<String> setManualBoost(int days, boolean isUpdate);

    /**
     * Triggers manual activities sync for a single subject by enabling a manual boost and updating sync config.
     *
     * @param subjectId identifier of the subject to refresh
     * @param days      how many days back to sync
     * @param isUpdate  whether already-known activities should be re-processed/updated
     */
    void setManualBoostForSubject(String subjectId, int days, boolean isUpdate);
}
