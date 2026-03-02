package io.github.rosinarasto.sync.adapter.strava.api;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityBatch;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto;

/**
 * Interface StravaDataSink.
 */
public interface StravaDataSink {

    /**
     * Persists a batch of activities for an athlete.
     *
     * @param batch batch of activities and related metadata
     * @return number of persisted (new) activities
     */
    long persistActivities(StravaActivityBatch batch);

    /**
     * Persists a weight measurement for an athlete.
     *
     * @param weight athlete weight measurement
     */
    void persistWeight(StravaAthleteWeightDto weight);
}
