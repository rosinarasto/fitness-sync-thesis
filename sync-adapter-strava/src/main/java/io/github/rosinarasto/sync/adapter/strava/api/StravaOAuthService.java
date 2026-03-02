package io.github.rosinarasto.sync.adapter.strava.api;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteDto;

/**
 * Public-facing API for completing the Strava OAuth flow.
 * <p>
 * This is the main entrypoint that embedding applications should use after receiving the {@code code}
 * from Strava.
 */
public interface StravaOAuthService {

    /**
     * Exchanges Strava authorization code for tokens and persists them for the athlete.
     *
     * @param code authorization code received from the Strava OAuth flow
     * @return minimal athlete identity information for the authenticated athlete
     */
    StravaAthleteDto exchangeAuthorizationCode(String code);
}
