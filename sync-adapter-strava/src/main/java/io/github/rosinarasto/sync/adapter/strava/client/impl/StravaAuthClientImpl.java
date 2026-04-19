package io.github.rosinarasto.sync.adapter.strava.client.impl;

import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.client.impl.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.config.StravaClientProperties;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAuthTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaRefreshTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.Map;

/**
 * Default implementation of {@link StravaAuthClient}.
 */
public class StravaAuthClientImpl implements StravaAuthClient {

    private static final URI STRAVA_TOKEN_URI = URI.create("https://www.strava.com/oauth/token");

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    private final String clientId;
    private final String clientSecret;

    private final StravaRequestFactory requestFactory;
    private final StravaTokenValidator stravaTokenValidator;

    public StravaAuthClientImpl(
            HttpService httpService,
            JsonMapper jsonMapper,
            StravaRequestFactory requestFactory,
            StravaTokenValidator stravaTokenValidator,
            StravaClientProperties clientProperties) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
        this.requestFactory = requestFactory;
        this.stravaTokenValidator = stravaTokenValidator;
        this.clientId = clientProperties.clientId();
        this.clientSecret = clientProperties.clientSecret();
    }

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
                STRAVA_TOKEN_URI,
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
                STRAVA_TOKEN_URI,
                Map.of(
                        "client_id", clientId,
                        "client_secret", clientSecret,
                        "refresh_token", refreshToken,
                        "grant_type", "refresh_token"
                )
        );
    }
}
