package io.github.rosinarasto.sync.core.api;

import java.util.List;

/**
 * Service responsible for creating and managing synchronization tasks related to athlete activities.
 */
public interface ActivitiesSyncTaskService {

    /**
     * Initializes (creates/enqueues) an activities synchronization task for the given athlete.
     *
     * @param athleteId identifier of the athlete to sync
     */
    void initActivitiesSyncTask(Long athleteId);

    /**
     * Triggers manual activities sync for all athletes by enabling a manual boost and updating per-athlete sync config.
     *
     * @param days     how many days back to sync
     * @param isUpdate whether already-known activities should be re-processed/updated
     * @return list of athlete identifiers that were boosted
     */
    List<Long> setManualBoost(int days, boolean isUpdate);

    /**
     * Triggers manual activities sync for a single athlete by enabling a manual boost and updating sync config.
     *
     * @param athleteId identifier of the athlete to refresh
     * @param days      how many days back to sync
     * @param isUpdate  whether already-known activities should be re-processed/updated
     */
    void setManualBoostForAthlete(Long athleteId, int days, boolean isUpdate);
}
