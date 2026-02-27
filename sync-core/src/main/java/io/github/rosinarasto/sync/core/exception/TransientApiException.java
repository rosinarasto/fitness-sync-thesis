package io.github.rosinarasto.sync.core.exception;

/**
 * Indicates a temporary (retryable) API failure.
 * <p>
 * This exception is typically used for intermittent upstream problems such as network timeouts
 * or 5xx responses where a subsequent attempt may succeed.
 */
public class TransientApiException extends RuntimeException {
    public TransientApiException() {
        super();
    }

    public TransientApiException(String message) {
        super(message);
    }

    public TransientApiException(String message, Throwable cause) {
        super(message, cause);
    }

    public TransientApiException(Throwable cause) {
        super(cause);
    }
}
