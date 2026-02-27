package io.github.rosinarasto.sync.adapter.strava.exception;

/**
 * Exception thrown when strava auth fails.
 */
public class StravaAuthException extends RuntimeException {

    public StravaAuthException(String message) {
        super(message);
    }

    public StravaAuthException(String message, Throwable cause) {
        super(message, cause);
    }
}