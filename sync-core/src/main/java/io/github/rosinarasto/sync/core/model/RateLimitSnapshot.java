package io.github.rosinarasto.sync.core.model;

import java.time.Instant;
import java.util.Optional;

/**
 * Snapshot of current rate limit quotas and usage as received from the remote system.
 *
 * @param general general purpose quota (might be empty)
 * @param read read quota (might be empty)
 * @param receivedAt time when this snapshot was obtained
 */
public record RateLimitSnapshot(
        Optional<RateLimitWindow> general,
        Optional<RateLimitWindow> read,
        Instant receivedAt
) {

    /**
     * Returns the most relevant available window, preferring {@code read} when present.
     */
    public Optional<RateLimitWindow> bestAvailableWindow() {
        return read.or(() -> general);
    }
}
