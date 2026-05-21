package io.github.rosinarasto.sync.core.exception;

/**
 * Indicates the remote API rejected the request due to missing/invalid credentials.
 * <p>
 * Depending on the context, this may be retryable after refreshing credentials or re-authorizing.
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException() {
        super();
    }

    public UnauthorizedException(String message) {
        super(message);
    }

    public UnauthorizedException(String message, Throwable cause) {
        super(message, cause);
    }

    public UnauthorizedException(Throwable cause) {
        super(cause);
    }
}
