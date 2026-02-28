package io.github.rosinarasto.sync.core.config.settings;

/**
 * Tuning knobs for {@code sync-core} rate limiting.
 * <p>
 * Intentionally kept as a plain type (no Spring Boot annotations) so sync-core stays portable.
 */
public record RateLimitSettings(
        int dailyReserve,
        int defaultInitialQuota,
        int safetyBuffer
) {

    public static RateLimitSettings defaults() {
        return new RateLimitSettings(
                50,
                100,
                5
        );
    }
}
