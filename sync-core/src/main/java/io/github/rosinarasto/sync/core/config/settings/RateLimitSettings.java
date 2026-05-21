package io.github.rosinarasto.sync.core.config.settings;

/**
 * Runtime settings for outbound API rate-limit planning.
 */
public record RateLimitSettings(
        int safetyBuffer
) {

    public static RateLimitSettings defaults() {
        return new RateLimitSettings(3);
    }
}