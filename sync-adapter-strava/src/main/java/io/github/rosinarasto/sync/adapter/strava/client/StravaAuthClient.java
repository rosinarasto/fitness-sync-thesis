package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.exception.HttpException;
import io.github.rosinarasto.sync.adapter.strava.exception.StravaAuthException;
import io.github.rosinarasto.sync.adapter.strava.model.AuthTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.model.RefreshTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.util.UrlUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.Map;
import java.util.Objects;

/**
 * HTTP client for strava auth endpoints.
 */
@Component
public class StravaAuthClient {

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    private final String clientId;
    private final String clientSecret;
    private final String tokenUrl;

    public StravaAuthClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            @Value("${strava.clientId}") String clientId,
            @Value("${strava.clientSecret}") String clientSecret,
            @Value("${strava.tokenUrl}") String tokenUrl) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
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
    public AuthTokenResponse exchangeAuthorizationCode(String code) {
        HttpRequest request = buildTokenRequest(code);

        try {
            var response = jsonMapper.mapJsonToObject(
                    httpService.sendRequestAndParseRawResponse(request), AuthTokenResponse.class
            );

            return response.orElseThrow(() -> new StravaAuthException("Failed to exchange authorization code."));
        } catch (HttpException e) {
            throw new StravaAuthException("Failed to exchange authorization code: " + e.getMessage(), e.getCause());
        }
    }

    /**
     * Refreshes Strava access token using a refresh token.
     *
     * @param refreshToken refresh token previously issued by Strava
     * @return new token response
     */
    public RefreshTokenResponse refreshToken(String refreshToken) {
        HttpRequest request = buildRefreshTokenRequest(refreshToken);

        try {
            var response = jsonMapper.mapJsonToObject(
                    httpService.sendRequestAndParseRawResponse(request), RefreshTokenResponse.class
            );

            return response.orElseThrow(() -> new StravaAuthException("Failed to refresh token."));
        } catch (HttpException e) {
            throw new StravaAuthException("Failed to refresh token: " + e.getMessage(), e.getCause());
        }
    }

    private HttpRequest buildTokenRequest(String code) {
        return HttpRequest.newBuilder(URI.create(tokenUrl))
                .POST(HttpRequest.BodyPublishers.ofString(
                        UrlUtils.getFormDataAsString(Map.of(
                                "client_id", clientId,
                                "client_secret", clientSecret,
                                "code", code,
                                "grant_type", "authorization_code"
                        ))
                ))
                .header("Accept", "application/json")
                .build();
    }

    private HttpRequest buildRefreshTokenRequest(String refreshToken) {
        return HttpRequest.newBuilder(URI.create(tokenUrl))
                .POST(HttpRequest.BodyPublishers.ofString(
                        UrlUtils.getFormDataAsString(Map.of(
                                "client_id", clientId,
                                "client_secret", clientSecret,
                                "refresh_token", Objects.requireNonNull(refreshToken),
                                "grant_type", "refresh_token"
                        ))
                ))
                .header("Accept", "application/json")
                .build();
    }
}
