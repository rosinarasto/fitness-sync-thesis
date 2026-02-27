package io.github.rosinarasto.sync.adapter.strava.exception;

/**
 * Thrown to indicate that an error response was returned by Strava API
 */
public class HttpException extends RuntimeException {

    public HttpException(String message) {
        super(message);
    }

}
