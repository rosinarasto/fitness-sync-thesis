package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.api.StravaOAuthService;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.AthleteDto;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Default implementation of {@link StravaOAuthService}.
 */
@Service
public class StravaOAuthServiceImpl implements StravaOAuthService {

    private final StravaAuthClient stravaAuthClient;
    private final StravaTokenRepository stravaTokenRepository;

    public StravaOAuthServiceImpl(
            StravaAuthClient stravaAuthClient,
            StravaTokenRepository stravaTokenRepository
    ) {
        this.stravaAuthClient = stravaAuthClient;
        this.stravaTokenRepository = stravaTokenRepository;
    }

    @Override
    public AthleteDto exchangeAuthorizationCode(String code) {
        var token = stravaAuthClient.exchangeAuthorizationCode(code);

        stravaTokenRepository.save(
                new StravaTokenEntity(
                        token.athlete().id(),
                        token.accessToken(),
                        token.refreshToken(),
                        Instant.parse(token.expiresAt())
                )
        );

        return new AthleteDto(token.athlete().id(), token.athlete().firstName(), token.athlete().lastName());
    }
}
