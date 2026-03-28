package io.github.rosinarasto.sync.adapter.strava.api;

import java.time.Duration;

/**
 * Public-facing API for triggering activities synchronization.
 */
public interface ActivitiesSyncRequestService {

    /**
     * Triggers manual activities sync for all athletes by enabling a manual boost and updating per-athlete sync params.
     *
     * @param lookBackWindow overlap window used for activity sync requests
     * @param isUpdate whether already-known activities should be re-processed/updated
     */
    void refreshActivities(Duration lookBackWindow, boolean isUpdate);

    /**
     * Triggers manual activities sync for a single athlete by enabling a manual boost and updating sync params.
     *
     * @param athleteId athlete id
     * @param lookBackWindow overlap window used for activity sync requests
     * @param isUpdate  whether already-known activities should be re-processed/updated
     */
    void refreshAthleteActivities(Long athleteId, Duration lookBackWindow, boolean isUpdate);
}
