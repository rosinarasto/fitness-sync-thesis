package io.github.rosinarasto.sync.adapter.strava.model;

/**
 * Phase of incremental Strava activities synchronization.
 */
public enum StravaActivitiesCursorPhase {
    /**
     * Fetching paged list of activity IDs.
     */
    LIST_IDS,
    /**
     * Fetching activity details for previously collected IDs.
     */
    FETCH_DETAILS
}
