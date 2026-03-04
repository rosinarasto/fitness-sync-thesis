package io.github.rosinarasto.sync.core.api;

import java.util.List;

/**
 * Service responsible for creating and managing synchronization tasks related to athlete weight.
 */
public interface WeightSyncTaskService {

    /**
     * Initializes (creates/enqueues) a weight synchronization task for the given athlete.
     *
     * @param athleteId identifier of the athlete to sync
     */
    void initWeightSyncTask(Long athleteId);

    /**
     * Applies a manual boost for all athletes.
     *
     * @return list of athlete identifiers that were boosted
     */
    List<Long> setManualBoost();

    /**
     * Applies a manual boost for a specific athlete.
     *
     * @param athleteId identifier of the athlete to boost
     */
    void setManualBoostForAthlete(Long athleteId);
}
