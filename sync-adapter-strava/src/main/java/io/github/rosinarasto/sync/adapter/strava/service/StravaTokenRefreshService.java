package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Internal service responsible for Strava OAuth token refresh.
 * <p>
 * This is intentionally not part of the public adapter API ({@code io.github.rosinarasto.sync.adapter.strava.api.StravaOAuthService}),
 * which remains focused on the authorization-code exchange step.
 */
@Service
public class StravaTokenRefreshService {

    private final StravaAuthClient stravaAuthClient;
    private final StravaTokenValidator stravaTokenValidator;

    public StravaTokenRefreshService(
            StravaAuthClient stravaAuthClient,
            StravaTokenValidator stravaTokenValidator
    ) {
        this.stravaAuthClient = stravaAuthClient;
        this.stravaTokenValidator = stravaTokenValidator;
    }

    /**
     * Refreshes the access token values in the given entity (in-memory).
     * <p>
     * Callers are responsible for persisting the updated entity.
     *
     * @param stravaToken persisted token entity to refresh
     */
    public void refreshAccessToken(StravaTokenEntity stravaToken) {
        stravaTokenValidator.validateTokenEntity(stravaToken);
        stravaTokenValidator.validateRefreshToken(stravaToken.getRefreshToken());

        var tokenResponse = stravaAuthClient.refreshToken(stravaToken.getRefreshToken());

        // Strava refresh token response returns expires_at as epoch seconds.
        stravaToken.setAccessExpiration(Instant.ofEpochSecond(tokenResponse.expiresAt()));
        stravaToken.setAccessToken(tokenResponse.accessToken());
        stravaToken.setRefreshToken(tokenResponse.refreshToken());
    }
}
