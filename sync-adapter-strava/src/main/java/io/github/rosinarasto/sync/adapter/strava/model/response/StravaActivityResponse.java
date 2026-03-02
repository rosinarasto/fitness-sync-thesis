package io.github.rosinarasto.sync.adapter.strava.model.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing the strava activity response returned by Strava.
 */
public record StravaActivityResponse(String id,
                                     Double calories,
                                     @JsonProperty("start_date") String startDate,
                                     @JsonProperty("start_date_local") String startDateLocal,
                                     @JsonProperty("sport_type") String sportType,
                                     Double distance,
                                     @JsonProperty("total_elevation_gain") Double totalElevationGain,
                                     @JsonProperty("average_speed") Double averageSpeed,
                                     @JsonProperty("max_speed") Double maxSpeed,
                                     @JsonProperty("elapsed_time") Double elapsedTime) {
}
