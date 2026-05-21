package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.model.HttpStatusCode;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import io.github.rosinarasto.sync.core.exception.RateLimitExceededException;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.exception.UnauthorizedException;
import io.github.rosinarasto.sync.core.util.BodyTruncator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * Service responsible for http.
 */
public class HttpService {

    private static final Logger log = LoggerFactory.getLogger(HttpService.class);

    private final HttpClient client;

    public HttpService(
            HttpClient httpClient
    ) {
        this.client = httpClient;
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
    public HttpResponse<String> sendRequestAndReturnRawResponse(HttpRequest request) {
        try {
            return client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
        } catch (InterruptedException ex) {
            // Preserve interrupt status so the caller (executor/thread pool) can handle shutdown/cancellation properly.
            Thread.currentThread().interrupt();
            log.warn("HTTP call interrupted: {}", ex.getMessage(), ex);
            throw new TransientApiException("Communication error with Strava (interrupted)", ex);
        } catch (IOException ex) {
            log.error("I/O exception during call: {}", ex.getMessage(), ex);
            throw new TransientApiException("Communication error with Strava", ex);
        }
    }

    public void resolveStatus(HttpResponse<String> response) {
        int statusCode = response.statusCode();

        if (!HttpStatusCode.isValidHttpStatusCode(statusCode)) {
            log.error(
                    "Request failed with unknown HTTP status: {} {} -> status={} body={}",
                    response.request().method(),
                    response.request().uri(),
                    statusCode,
                    BodyTruncator.truncate(response.body())
            );
            throw new TransientApiException(
                    "Unknown HTTP status from Strava: " + statusCode + ", body: " + BodyTruncator.truncate(response.body())
            );
        }

        if (HttpStatusCode.is2xxSuccessful(statusCode)) {
            return;
        }

        log.error(
                "Request failed: {} {} -> status={} body={}",
                response.request().method(),
                response.request().uri(),
                statusCode,
                BodyTruncator.truncate(response.body())
        );

        if (statusCode == HttpStatusCode.TOO_MANY_REQUESTS.code()) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded from Strava: " + BodyTruncator.truncate(response.body()) + ", status code: " + statusCode
            );
        }

        if (statusCode == HttpStatusCode.UNAUTHORIZED.code() || statusCode == HttpStatusCode.FORBIDDEN.code()) {
            throw new UnauthorizedException(
                    "Unauthorized response from Strava: " + BodyTruncator.truncate(response.body()) + ", status code: " + statusCode
            );
        }

        if (HttpStatusCode.is5xxServerError(statusCode)) {
            throw new TransientApiException(
                    "Transient server error from Strava: " + BodyTruncator.truncate(response.body()) + ", status code: " + statusCode
            );
        }

        // Non-2xx (e.g. 400/404/422) -> treat as non-retryable by default.
        throw new PermanentApiException(
                "Permanent error from Strava: " + BodyTruncator.truncate(response.body()) + ", status code: " + statusCode
        );
    }
}
