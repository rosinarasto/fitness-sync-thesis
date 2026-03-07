package io.github.rosinarasto.sync.adapter.strava.api;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto;

/**
 * Interface StravaDataSink.
 */
public interface StravaDataSink {

    /**
     * Persists a single activity for an athlete.
     * <p>
     * This method is intended for incremental synchronization.
     *
     * @param athleteId athlete id
     * @param activity activity payload
     * @param isUpdate whether this write is part of an update run
     * @return 1 if this was a new activity, 0 if it already existed (optional semantics)
     */
    long persistActivity(Long athleteId, StravaActivityDto activity, boolean isUpdate);

    /**
     * Persists a weight measurement for an athlete.
     *
     * @param weight athlete weight measurement
     */
    void persistWeight(StravaAthleteWeightDto weight);
}
