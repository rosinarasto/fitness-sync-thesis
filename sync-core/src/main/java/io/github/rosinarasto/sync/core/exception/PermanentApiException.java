package io.github.rosinarasto.sync.core.exception;

/**
 * Indicates a non-retryable API failure.
 * <p>
 * Use this exception when the caller should not attempt to retry the operation because the
 * underlying problem is considered permanent (e.g. invalid request, unsupported operation).
 */
public class PermanentApiException extends RuntimeException {
    public PermanentApiException() {
        super();
    }

    public PermanentApiException(String message) {
        super(message);
    }

    public PermanentApiException(String message, Throwable cause) {
        super(message, cause);
    }

    public PermanentApiException(Throwable cause) {
        super(cause);
    }
}
