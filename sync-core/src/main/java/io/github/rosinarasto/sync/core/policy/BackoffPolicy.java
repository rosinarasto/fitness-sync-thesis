package io.github.rosinarasto.sync.core.policy;

import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Computes the delay to wait before the next sync attempt after consecutive failures.
 * <p>
 * This policy implements an exponential backoff strategy in hours:
 * <ul>
 *   <li>1st failure - 1 hour</li>
 *   <li>2nd failure - 2 hours</li>
 *   <li>3rd failure - 4 hours</li>
 *   <li>...
 * </ul>
 * The computed delay is capped at 24 hours to avoid excessively long pauses.
 */
@Component
public class BackoffPolicy {

    /**
     * Returns the next delay based on the number of consecutive failures.
     *
     * @param consecutiveFailures number of failures in a row (0 or negative is treated as 0)
     * @return delay until the next attempt (between 1 and 24 hours inclusive)
     */
    public Duration nextDelay(int consecutiveFailures) {
        int exponent = Math.max(0, consecutiveFailures - 1);

        long delayHours = (long) Math.pow(2, exponent);

        long cappedHours = Math.min(24, delayHours);

        return Duration.ofHours(cappedHours);
    }
}
