package io.github.rosinarasto.sync.core.api;

import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;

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
     * Returns how many calls are allowed to be executed at the moment.
     *
     * @return number of calls allowed right now
     */
    int allowedNow();
}
