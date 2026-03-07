package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.client.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAuthTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaRefreshTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import org.springframework.beans.factory.annotation.Value;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.Map;

/**
 * HTTP client for strava auth endpoints.
 */
public class StravaAuthClient {

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    private final String clientId;
    private final String clientSecret;
    private final String tokenUrl;

    private final StravaRequestFactory requestFactory;
    private final StravaTokenValidator stravaTokenValidator;

    public StravaAuthClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            StravaRequestFactory requestFactory,
            StravaTokenValidator stravaTokenValidator,
            @Value("${strava.clientId}") String clientId,
            @Value("${strava.clientSecret}") String clientSecret,
            @Value("${strava.tokenUrl}") String tokenUrl) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
        this.requestFactory = requestFactory;
        this.stravaTokenValidator = stravaTokenValidator;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.tokenUrl = tokenUrl;
    }

    /**
     * Exchanges the OAuth authorization code received from the Strava consent flow for access and refresh tokens.
     *
     * @param code authorization code received from Strava
     * @return token response containing access token, refresh token and athlete info
     */
    public StravaAuthTokenResponse exchangeAuthorizationCode(String code) {
        stravaTokenValidator.validateAuthorizationCode(code);

        HttpRequest request = buildTokenRequest(code);
        var response = httpService.sendRequestAndReturnRawResponse(request);
        httpService.resolveStatus(response);

        return jsonMapper.mapJsonToObject(
                response.body(),
                StravaAuthTokenResponse.class
        );
    }

    /**
     * Refreshes Strava access token using a refresh token.
     *
     * @param refreshToken refresh token previously issued by Strava
     * @return new token response
     */
    public StravaRefreshTokenResponse refreshToken(String refreshToken) {
        stravaTokenValidator.validateRefreshToken(refreshToken);

        HttpRequest request = buildRefreshTokenRequest(refreshToken);
        var response = httpService.sendRequestAndReturnRawResponse(request);
        httpService.resolveStatus(response);

        return jsonMapper.mapJsonToObject(
                response.body(),
                StravaRefreshTokenResponse.class
        );
    }

    private HttpRequest buildTokenRequest(String code) {
        return requestFactory.formPost(
                URI.create(tokenUrl),
                Map.of(
                        "client_id", clientId,
                        "client_secret", clientSecret,
                        "code", code,
                        "grant_type", "authorization_code"
                )
        );
    }

    private HttpRequest buildRefreshTokenRequest(String refreshToken) {
        return requestFactory.formPost(
                URI.create(tokenUrl),
                Map.of(
                        "client_id", clientId,
                        "client_secret", clientSecret,
                        "refresh_token", refreshToken,
                        "grant_type", "refresh_token"
                )
        );
    }
}
