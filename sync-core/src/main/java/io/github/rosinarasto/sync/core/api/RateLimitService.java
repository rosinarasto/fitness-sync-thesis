package io.github.rosinarasto.sync.core.api;

import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import java.time.Duration;

/**
 * Stores and provides current rate limiting information for outbound calls performed by the sync subsystem.
 */
public interface RateLimitService {

    /**
     * Updates the current rate limit snapshot.
     *
     * @param rateLimitSnapshot latest rate limit values
     */
    void update(RateLimitSnapshot rateLimitSnapshot);

    /**
     * Returns how many calls are allowed to be executed in the given time horizon.
     *
     * @param horizon planning horizon (usually the scheduler tick interval)
     * @return number of calls allowed in the horizon
     */
    int allowedFor(Duration horizon);
}
