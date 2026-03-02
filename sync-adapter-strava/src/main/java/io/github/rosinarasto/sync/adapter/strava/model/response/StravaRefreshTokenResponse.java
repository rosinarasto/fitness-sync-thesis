package io.github.rosinarasto.sync.adapter.strava.model.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing the refresh token response returned by Strava.
 */
public record StravaRefreshTokenResponse(@JsonProperty("access_token") String accessToken,
                                         @JsonProperty("refresh_token") String refreshToken,
                                         @JsonProperty("expires_at") String expiresAt) {
}
