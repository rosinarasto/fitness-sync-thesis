package io.github.rosinarasto.sync.core.model;

import java.time.Instant;

/**
 * Snapshot of current rate limit quotas and usage as received from the remote system.
 *
 * @param general general purpose quota
 * @param read read quota
 * @param receivedAt time when this snapshot was obtained
 */
public record RateLimitSnapshot(
        RateLimitWindow general,
        RateLimitWindow read,
        Instant receivedAt
) {
}
