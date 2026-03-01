package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.gateway.StravaGateway;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Service responsible for token management.
 */
@Service
public class TokenManagementService {
    private final Logger logger = LoggerFactory.getLogger(TokenManagementService.class);

    private final StravaTokenRepository stravaTokenRepository;

    private final StravaGateway stravaGateway;

    private final Clock clock;

    public TokenManagementService(
            StravaTokenRepository stravaTokenRepository,
            StravaGateway stravaGateway,
            Clock clock
    ) {
        this.stravaTokenRepository = stravaTokenRepository;
        this.stravaGateway = stravaGateway;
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

        stravaGateway.refreshAccessToken(stravaToken);

        if (stravaToken.getAccessToken() == null || stravaToken.getRefreshToken() == null || stravaToken.getAccessExpiration() == null) {
            logger.warn(
                    "Cannot refresh Strava access token for athleteId={}, expiresAt={}",
                    stravaToken.getAthleteId(),
                    stravaToken.getAccessExpiration()
            );
        } else {
            stravaTokenRepository.save(stravaToken);

            logger.info(
                    "Strava token refreshed for athleteId={}, expiresAt={}",
                    stravaToken.getAthleteId(),
                    stravaToken.getAccessExpiration()
            );
        }
    }
}
