package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAuthTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaRefreshTokenResponse;

/**
 * HTTP client for strava auth endpoints.
 */
public interface StravaAuthClient {

    /**
     * Exchanges the OAuth authorization code received from the Strava consent flow for access and refresh tokens.
     *
     * @param code authorization code received from Strava
     * @return token response containing access token, refresh token and athlete info
     */
    StravaAuthTokenResponse exchangeAuthorizationCode(String code);

    /**
     * Refreshes Strava access token using a refresh token.
     *
     * @param refreshToken refresh token previously issued by Strava
     * @return new token response
     */
    StravaRefreshTokenResponse refreshToken(String refreshToken);
}
