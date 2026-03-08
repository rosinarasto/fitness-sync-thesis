package io.github.rosinarasto.sync.adapter.strava.service.validator;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.core.util.Validation;
import org.springframework.util.StringUtils;

public class StravaTokenValidator {

    public StravaTokenValidator() {
    }

    public void validateAthleteId(Long athleteId) {
        Validation.requireNonNull(athleteId, "Athlete ID must be provided.");
        Validation.requirePositive(athleteId, "Athlete ID must be a positive number.");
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
        Validation.requireNonNull(stravaToken, "Strava token must be provided.");
        validateAccessToken(stravaToken.getAccessToken());
    }

    private void validateHasText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(message);
        }
    }
}