package io.github.rosinarasto.sync.core.api;

import java.util.List;

/**
 * Shared API for managing synchronization task status (e.g. boosting priority) for a given sync task type.
 * <p>
 * Specific sync task services (e.g. activities/weight) should extend this interface and provide
 * task-type-specific initialization methods.
 */
public interface SyncTaskService {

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

