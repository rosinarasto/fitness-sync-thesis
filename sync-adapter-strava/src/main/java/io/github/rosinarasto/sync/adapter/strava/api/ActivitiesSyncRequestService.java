package io.github.rosinarasto.sync.adapter.strava.api;

/**
 * Public-facing API for triggering activities synchronization.
 */
public interface ActivitiesSyncRequestService {

    /**
     * Triggers manual activities sync for all athletes by enabling a manual boost and updating per-athlete sync params.
     *
     * @param days     how many days back to sync
     * @param isUpdate whether already-known activities should be re-processed/updated
     */
    void refreshActivities(int days, boolean isUpdate);

    /**
     * Triggers manual activities sync for a single athlete by enabling a manual boost and updating sync params.
     *
     * @param athleteId athlete id
     * @param days      how many days back to sync
     * @param isUpdate  whether already-known activities should be re-processed/updated
     */
    void refreshAthleteActivities(String athleteId, int days, boolean isUpdate);
}
