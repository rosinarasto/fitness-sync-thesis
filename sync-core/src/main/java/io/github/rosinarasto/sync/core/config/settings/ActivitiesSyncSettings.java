package io.github.rosinarasto.sync.core.config.settings;

import java.time.Duration;

/**
 * Global default settings for activities synchronization.
 * <p>
 * These are intentionally global (not per-athlete) to keep the persistence model minimal.
 * Manual sync requests may temporarily override these defaults via task status fields.
 */
public record ActivitiesSyncSettings(
        Duration defaultLookBackWindow,
        boolean defaultIsUpdate
) {

    public static ActivitiesSyncSettings defaults() {
        return new ActivitiesSyncSettings(Duration.ofDays(15), false);
    }
}
