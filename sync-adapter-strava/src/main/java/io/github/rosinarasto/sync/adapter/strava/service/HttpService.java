package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.exception.UnauthorizedException;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import io.github.rosinarasto.sync.core.exception.RateLimitExceededException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * Service responsible for http.
 */
@Service
public class HttpService {

    private final Logger logger = LoggerFactory.getLogger(HttpService.class);

    private final HttpClient client;

    private final RateLimitService rateLimitService;

    private final RateLimitParser rateLimitParser;

    public HttpService(
            HttpClient httpClient,
            RateLimitService rateLimitService,
            RateLimitParser rateLimitParser
    ) {
        this.client = httpClient;
        this.rateLimitService = rateLimitService;
        this.rateLimitParser = rateLimitParser;
    }

    /**
     * Sends an HTTP request to Strava and returns the raw response body.
     * <p>
     * This method also:
     * <ul>
     *     <li>translates non-2xx responses into domain-specific exceptions to drive retry/backoff behavior</li>
     *     <li>parses Strava rate-limit headers and publishes them to {@link RateLimitService}</li>
     * </ul>
     *
     * @param request HTTP request to send
     * @return raw response body
     */
    public String sendRequestAndParseRawResponse(HttpRequest request) {
        try {
            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );

            resolveStatus(response);

            rateLimitParser.parse(response.headers()).ifPresent(rateLimitService::update);

            return response.body();
        } catch (InterruptedException | IOException ex) {
            logger.error("Exception during call: {}", ex.getMessage(), ex);
            throw new TransientApiException("Communication error with Strava", ex);
        }
    }

    private void resolveStatus(HttpResponse<String> response) {
        HttpStatus status = HttpStatus.resolve(response.statusCode());
        if (status == null || status.is2xxSuccessful()) {
            return;
        }

        // Log error and throw an exception to trigger retry.
        logger.error("Request failed with HTTP status: {} and body: {}, retrying...", response.statusCode(), response.body());

        if (status == HttpStatus.TOO_MANY_REQUESTS) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded from Strava: " + response.body() + ", status code: " + response.statusCode()
            );
        }

        if (status == HttpStatus.UNAUTHORIZED || status == HttpStatus.FORBIDDEN) {
            throw new UnauthorizedException(
                    "Unauthorized response from Strava: " + response.body() + ", status code: " + response.statusCode()
            );
        }

        if (status.is5xxServerError()) {
            throw new TransientApiException(
                    "Transient server error from Strava: " + response.body() + ", status code: " + response.statusCode()
            );
        }

        // Non-2xx (e.g. 400/404/422) -> treat as non-retryable by default.
        throw new PermanentApiException(
                "Permanent error from Strava: " + response.body() + ", status code: " + response.statusCode()
        );
    }
}
