package io.github.rosinarasto.sync.core.config.settings;

import io.github.rosinarasto.sync.core.util.TickIntervalValidator;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.LongSupplier;

/**
 * Resolver that lazily derives fairness-oriented scoring from the current candidate population
 * and request budget and caches the result for a bounded refresh interval.
 */
public final class AutoTunedSyncScoringSettingsResolver implements SyncScoringSettingsResolver {

    private final LongSupplier candidateCountSupplier;
    private final SyncScoringSettings fallbackSettings;
    private final Clock clock;
    private final Duration refreshInterval;

    private CachedResolution cachedResolution;

    public AutoTunedSyncScoringSettingsResolver(
            LongSupplier candidateCountSupplier,
            SyncScoringSettings fallbackSettings,
            Clock clock,
            Duration refreshInterval
    ) {
        this.candidateCountSupplier = candidateCountSupplier;
        this.fallbackSettings = fallbackSettings;
        this.clock = clock;
        TickIntervalValidator.validate(refreshInterval);
        this.refreshInterval = refreshInterval;
    }

    @Override
    public synchronized SyncScoringSettings resolve(Duration tickInterval, int allowedRequestsPerTick) {
        Instant now = clock.instant();
        if (cachedResolution != null
                && cachedResolution.allowedRequestsPerTick() == allowedRequestsPerTick
                && cachedResolution.tickInterval().equals(tickInterval)
                && now.isBefore(cachedResolution.refreshAfter())) {
            return cachedResolution.settings();
        }

        long candidateCount = candidateCountSupplier.getAsLong();
        if (candidateCount <= 0 || allowedRequestsPerTick <= 0) {
            return fallbackSettings;
        }

        int boundedCandidateCount = candidateCount >= Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : (int) candidateCount;

        SyncScoringSettings resolved = SyncScoringSettings.recommendedSyncScoringSettings(
                boundedCandidateCount,
                tickInterval,
                allowedRequestsPerTick
        );
        cachedResolution = new CachedResolution(
                tickInterval,
                allowedRequestsPerTick,
                resolved,
                now.plus(refreshInterval)
        );
        return resolved;
    }

    private record CachedResolution(
            Duration tickInterval,
            int allowedRequestsPerTick,
            SyncScoringSettings settings,
            Instant refreshAfter
    ) {}
}
