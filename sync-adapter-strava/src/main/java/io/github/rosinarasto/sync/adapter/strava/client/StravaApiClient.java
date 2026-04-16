package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAthleteWeightResponse;

import java.time.Duration;
import java.time.Instant;

/**
 * HTTP client for strava api endpoints.
 */
public interface StravaApiClient {

    /**
     * Fetches a page of activity IDs for the authenticated athlete.
     *
     * @param accessToken Strava OAuth access token
     * @param pageNumber  page number to request (1-based)
     * @param lookBackWindow overlap window used when querying activities
     * @param fetchedUntil last fetched timestamp used as a refresh cursor (ignored for update runs)
     * @param isUpdate     update run scans the whole time window, refresh run uses cursor within the time window
     * @return array of activity stubs (containing at least the activity ID)
     */
    StravaActivitiesResponse[] getActivitiesForAthlete(
            String accessToken,
            int pageNumber,
            Duration lookBackWindow,
            Instant fetchedUntil,
            boolean isUpdate
    );

    /**
     * Fetches full activity detail for a specific activity ID.
     *
     * @param accessToken Strava OAuth access token
     * @param id          Strava activity ID
     * @return activity details returned by Strava
     */
    StravaActivityResponse fetchActivity(String accessToken, Long id);

    /**
     * Fetches current athlete profile information used by this application (currently weight).
     *
     * @param accessToken Strava OAuth access token
     * @return athlete response returned by Strava
     */
    StravaAthleteWeightResponse fetchAthleteWeight(String accessToken);
}
