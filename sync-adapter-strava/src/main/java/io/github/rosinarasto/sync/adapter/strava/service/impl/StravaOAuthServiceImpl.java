package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.api.StravaOAuthService;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteDto;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaAthleteMapper;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Default implementation of {@link StravaOAuthService}.
 */
@Service
public class StravaOAuthServiceImpl implements StravaOAuthService {

    private final StravaAuthClient stravaAuthClient;
    private final StravaAthleteMapper stravaAthleteMapper;
    private final StravaTokenRepository stravaTokenRepository;
    private final StravaTokenValidator stravaTokenValidator;

    public StravaOAuthServiceImpl(
            StravaAuthClient stravaAuthClient,
            StravaAthleteMapper stravaAthleteMapper,
            StravaTokenRepository stravaTokenRepository,
            StravaTokenValidator stravaTokenValidator
    ) {
        this.stravaAuthClient = stravaAuthClient;
        this.stravaAthleteMapper = stravaAthleteMapper;
        this.stravaTokenRepository = stravaTokenRepository;
        this.stravaTokenValidator = stravaTokenValidator;
    }

    @Override
    public StravaAthleteDto exchangeAuthorizationCode(String code) {
        stravaTokenValidator.validateAuthorizationCode(code);

        var token = stravaAuthClient.exchangeAuthorizationCode(code);

        if (token.expiresAt() == null) {
            throw new IllegalStateException("Strava token response is missing expires_at");
        }

        stravaTokenRepository.save(
                new StravaTokenEntity(
                        token.athlete().id(),
                        token.accessToken(),
                        token.refreshToken(),
                        Instant.ofEpochSecond(token.expiresAt())
                )
        );

        return stravaAthleteMapper.toDto(token.athlete());
    }
}
