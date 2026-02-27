package io.github.rosinarasto.sync.adapter.strava.exception;

/**
 * Exception thrown when strava api fails.
 */
public class StravaApiException extends RuntimeException {

    public StravaApiException(String message) {
        super(message);
    }

    public StravaApiException(String message, Throwable throwable) {
        super(message, throwable);
    }
}
