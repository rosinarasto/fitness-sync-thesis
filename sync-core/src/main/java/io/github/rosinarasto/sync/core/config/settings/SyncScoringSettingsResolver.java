package io.github.rosinarasto.sync.core.config.settings;

import java.time.Duration;

/**
 * Resolves scoring settings for a concrete engine tick.
 */
public interface SyncScoringSettingsResolver {

    /**
     * Returns the scoring settings that should be used for the current tick.
     *
     * @param tickInterval expected interval between engine ticks
     * @param allowedRequestsPerTick currently available request budget for the tick
     */
    SyncScoringSettings resolve(Duration tickInterval, int allowedRequestsPerTick);
}
