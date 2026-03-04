package io.github.rosinarasto.sync.core.api;

import java.util.List;

/**
 * Service responsible for creating and managing synchronization tasks related to subject weight.
 */
public interface WeightSyncTaskService {

    /**
     * Initializes (creates/enqueues) a weight synchronization task for the given subject.
     *
     * @param subjectId identifier of the subject to sync
     */
    void initWeightSyncTask(String subjectId);

    /**
     * Applies a manual boost for all subjects.
     *
     * @return list of subject identifiers that were boosted
     */
    List<String> setManualBoost();

    /**
     * Applies a manual boost for a specific subject.
     *
     * @param subjectId identifier of the subject to boost
     */
    void setManualBoostForSubject(String subjectId);
}
