package io.github.rosinarasto.sync.core.policy;

import io.github.rosinarasto.sync.core.exception.RateLimitExceededException;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.exception.UnauthorizedException;
import org.springframework.stereotype.Component;

/**
 * Determines whether a failed sync attempt should be retried based on the encountered exception.
 * <p>
 * This policy is meant to capture failures that are usually recoverable (e.g. temporary upstream
 * errors, rate limiting, or short-lived authorization issues).
 */
@Component
public class RetryPolicy {

    /**
     * Evaluates if the provided exception is considered retryable.
     *
     * @param e exception thrown by a sync attempt
     * @return {@code true} if the error is transient/retryable; {@code false} otherwise
     */
    public boolean shouldRetry(Exception e) {
        return e instanceof TransientApiException
                || e instanceof RateLimitExceededException
                || e instanceof UnauthorizedException;
    }
}
