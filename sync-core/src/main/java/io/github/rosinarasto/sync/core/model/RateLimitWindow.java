package io.github.rosinarasto.sync.core.model;

/**
 * Rate limit window definition and usage counters.
 *
 * @param shortLimit short-term quota
 * @param longLimit long-term quota
 * @param shortUsage short-term usage
 * @param longUsage long-term usage
 */
public record RateLimitWindow(
        int shortLimit,
        int longLimit,
        int shortUsage,
        int longUsage
) {
}
