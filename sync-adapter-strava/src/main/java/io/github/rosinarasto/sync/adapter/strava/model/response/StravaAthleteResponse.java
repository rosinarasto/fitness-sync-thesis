package io.github.rosinarasto.sync.adapter.strava.model.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data transfer object (DTO) for athlete.
 */
public record StravaAthleteResponse(
        @JsonProperty("id") String id,
        @JsonProperty("firstname") String firstName,
        @JsonProperty("lastname") String lastName
) {
}
