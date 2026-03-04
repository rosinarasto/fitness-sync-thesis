package io.github.rosinarasto.sync.adapter.strava.api;

/**
 * Public-facing API for triggering weight synchronization.
 */
public interface WeightSyncRequestService {

    /**
     * Triggers manual weight sync for all athletes.
     */
    void refreshWeights();

    /**
     * Triggers manual weight sync for a single athlete.
     *
     * @param athleteId athlete id
     */
    void refreshAthleteWeight(String athleteId);
}
