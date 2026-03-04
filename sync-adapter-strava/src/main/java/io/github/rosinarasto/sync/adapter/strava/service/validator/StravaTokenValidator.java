package io.github.rosinarasto.sync.adapter.strava.service.validator;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class StravaTokenValidator {

    private final StravaTokenRepository stravaTokenRepository;

    public StravaTokenValidator(StravaTokenRepository stravaTokenRepository) {
        this.stravaTokenRepository = stravaTokenRepository;
    }

    public void validateAthleteId(Long athleteId) {
        validateRequired(athleteId, "Athlete ID must be provided.");
        validatePositive(athleteId, "Athlete ID must be a positive number.");
        if (!stravaTokenRepository.existsById(athleteId)) {
            throw new IllegalArgumentException("Athlete ID does not exist in Strava tokens.");
        }
    }

    public void validateAccessToken(String accessToken) {
        validateHasText(accessToken, "Access token must be provided.");
    }

    public void validateRefreshToken(String refreshToken) {
        validateHasText(refreshToken, "Refresh token must be provided.");
    }

    public void validateAuthorizationCode(String code) {
        validateHasText(code, "Authorization code must be provided.");
    }

    public void validateTokenEntity(StravaTokenEntity stravaToken) {
        validateRequired(stravaToken, "Strava token must be provided.");
        validateAccessToken(stravaToken.getAccessToken());
    }

    private void validateRequired(Object value, String message) {
        if (value == null) {
            throw new IllegalArgumentException(message);
        }
    }

    private void validatePositive(long value, String message) {
        if (value <= 0) {
            throw new IllegalArgumentException(message);
        }
    }

    private void validateHasText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(message);
        }
    }
}