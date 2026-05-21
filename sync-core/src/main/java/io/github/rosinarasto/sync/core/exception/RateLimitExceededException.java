package io.github.rosinarasto.sync.core.exception;

/**
 * Signals that the remote API rate limit has been exceeded.
 * <p>
 * Callers are expected to pause and retry later (often using a backoff strategy) rather than
 * failing permanently.
 */
public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException() {
        super();
    }

    public RateLimitExceededException(String message) {
        super(message);
    }

    public RateLimitExceededException(String message, Throwable cause) {
        super(message, cause);
    }

    public RateLimitExceededException(Throwable cause) {
        super(cause);
    }
}
