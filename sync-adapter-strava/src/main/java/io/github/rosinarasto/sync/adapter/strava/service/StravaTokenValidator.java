package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Objects;

@Component
public class StravaTokenValidator {

    private final StravaTokenRepository stravaTokenRepository;

    public StravaTokenValidator(StravaTokenRepository stravaTokenRepository) {
        this.stravaTokenRepository = stravaTokenRepository;
    }

    public void validateAthleteId(Long athleteId) {
        Objects.requireNonNull(athleteId, "Athlete ID must be provided.");
        if (athleteId <= 0) {
            throw new IllegalArgumentException("Athlete ID must be a positive number.");
        }
        if (!stravaTokenRepository.existsById(athleteId)) {
            throw new IllegalArgumentException("Athlete ID does not exist in Strava tokens.");
        }
    }

    public void validateAccessToken(String accessToken) {
        if (!StringUtils.hasText(accessToken)) {
            throw new IllegalArgumentException("Access token must be provided.");
        }
    }

    public void validateRefreshToken(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new IllegalArgumentException("Refresh token must be provided.");
        }
    }

    public void validateAuthorizationCode(String code) {
        if (!StringUtils.hasText(code)) {
            throw new IllegalArgumentException("Authorization code must be provided.");
        }
    }

    public void validateTokenEntity(StravaTokenEntity stravaToken) {
        Objects.requireNonNull(stravaToken, "Strava token must be provided.");
        validateAccessToken(stravaToken.getAccessToken());
    }
}