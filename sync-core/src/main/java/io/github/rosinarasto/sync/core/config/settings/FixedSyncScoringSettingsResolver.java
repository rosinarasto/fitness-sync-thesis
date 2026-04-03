package io.github.rosinarasto.sync.core.config.settings;

import java.time.Duration;

/**
 * Resolver that always returns the same configured settings.
 */
public final class FixedSyncScoringSettingsResolver implements SyncScoringSettingsResolver {

    private final SyncScoringSettings settings;

    public FixedSyncScoringSettingsResolver(SyncScoringSettings settings) {
        this.settings = settings;
    }

    @Override
    public SyncScoringSettings resolve(Duration tickInterval, int allowedRequestsPerTick) {
        return settings;
    }
}
