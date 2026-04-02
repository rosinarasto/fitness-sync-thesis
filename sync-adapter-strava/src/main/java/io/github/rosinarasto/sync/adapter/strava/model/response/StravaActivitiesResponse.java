package io.github.rosinarasto.sync.adapter.strava.model.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing the strava activities response returned by Strava.
 */
public record StravaActivitiesResponse(
        Long id,
        @JsonProperty("start_date") String startDate
) {
}
