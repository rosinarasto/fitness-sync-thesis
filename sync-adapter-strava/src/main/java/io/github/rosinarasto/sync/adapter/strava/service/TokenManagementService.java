package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;

/**
 * Service responsible for token management.
 */
public class TokenManagementService {
    private static final Logger log = LoggerFactory.getLogger(TokenManagementService.class);

    private final StravaTokenRepository stravaTokenRepository;

    private final StravaTokenRefreshService stravaTokenRefreshService;

    private final Clock clock;

    public TokenManagementService(
            StravaTokenRepository stravaTokenRepository,
            StravaTokenRefreshService stravaTokenRefreshService,
            Clock clock
    ) {
        this.stravaTokenRepository = stravaTokenRepository;
        this.stravaTokenRefreshService = stravaTokenRefreshService;
        this.clock = clock;
    }

    /**
     * Ensures that the provided token entity contains a non-expired access token.
     * <p>
     * If the access token is expired (or expiration is missing), a refresh call is performed and the token is persisted.
     *
     * @param stravaToken token entity loaded from the database
     */
    public void ensureValidToken(StravaTokenEntity stravaToken) {
        if (stravaToken.getAccessExpiration() != null && stravaToken.getAccessExpiration().isAfter(clock.instant())) {
            return;
        }

        stravaTokenRefreshService.refreshAccessToken(stravaToken);

        if (stravaToken.getAccessToken() == null || stravaToken.getRefreshToken() == null || stravaToken.getAccessExpiration() == null) {
            log.error(
                    "Strava token refresh produced incomplete token state for athleteId={}, expiresAt={}",
                    stravaToken.getAthleteId(),
                    stravaToken.getAccessExpiration()
            );
            throw new TransientApiException("Strava token refresh returned incomplete token data");
        }

        stravaTokenRepository.save(stravaToken);

        log.info(
                "Strava token refreshed for athleteId={}, expiresAt={}",
                stravaToken.getAthleteId(),
                stravaToken.getAccessExpiration()
        );
    }
}
