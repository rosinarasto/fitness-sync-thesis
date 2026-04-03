package io.github.rosinarasto.sync.core.config.settings;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class AutoTunedSyncScoringSettingsResolverTest {

    @Test
    void resolve_derivesRecommendedSettingsFromCurrentUserCountAndTickBudget() {
        SyncScoringSettings fallback = SyncScoringSettings.defaults();
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        AutoTunedSyncScoringSettingsResolver resolver = new AutoTunedSyncScoringSettingsResolver(
                () -> 10_000L,
                fallback,
                clock,
                Duration.ofMinutes(15)
        );

        SyncScoringSettings resolved = resolver.resolve(Duration.ofMinutes(1), 20);

        assertEquals(Duration.ofMinutes(500), resolved.recentAttemptThreshold());
        assertEquals(23, resolved.recentAttemptPenalty());
    }

    @Test
    void resolve_returnsFallbackWhenUserCountIsNotPositive() {
        SyncScoringSettings fallback = SyncScoringSettings.defaults();
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        AutoTunedSyncScoringSettingsResolver resolver = new AutoTunedSyncScoringSettingsResolver(
                () -> 0L,
                fallback,
                clock,
                Duration.ofMinutes(15)
        );

        SyncScoringSettings resolved = resolver.resolve(Duration.ofMinutes(1), 20);

        assertSame(fallback, resolved);
    }

    @Test
    void resolve_returnsFallbackWhenBudgetIsNotPositive() {
        SyncScoringSettings fallback = SyncScoringSettings.defaults();
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        AutoTunedSyncScoringSettingsResolver resolver = new AutoTunedSyncScoringSettingsResolver(
                () -> 10_000L,
                fallback,
                clock,
                Duration.ofMinutes(15)
        );

        SyncScoringSettings resolved = resolver.resolve(Duration.ofMinutes(1), 0);

        assertSame(fallback, resolved);
    }

    @Test
    void resolve_reusesCachedSettingsWithinRefreshInterval() {
        SyncScoringSettings fallback = SyncScoringSettings.defaults();
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        AtomicInteger supplierCalls = new AtomicInteger();
        AutoTunedSyncScoringSettingsResolver resolver = new AutoTunedSyncScoringSettingsResolver(
                () -> {
                    supplierCalls.incrementAndGet();
                    return 10_000L;
                },
                fallback,
                clock,
                Duration.ofMinutes(15)
        );

        SyncScoringSettings first = resolver.resolve(Duration.ofMinutes(1), 20);
        clock.advance(Duration.ofMinutes(5));
        SyncScoringSettings second = resolver.resolve(Duration.ofMinutes(1), 20);

        assertSame(first, second);
        assertEquals(1, supplierCalls.get());
    }

    @Test
    void resolve_refreshesCacheAfterRefreshIntervalExpires() {
        SyncScoringSettings fallback = SyncScoringSettings.defaults();
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        AtomicInteger supplierCalls = new AtomicInteger();
        AutoTunedSyncScoringSettingsResolver resolver = new AutoTunedSyncScoringSettingsResolver(
                () -> {
                    int call = supplierCalls.incrementAndGet();
                    return call == 1 ? 10_000L : 5_000L;
                },
                fallback,
                clock,
                Duration.ofMinutes(15)
        );

        SyncScoringSettings first = resolver.resolve(Duration.ofMinutes(1), 20);
        clock.advance(Duration.ofMinutes(16));
        SyncScoringSettings second = resolver.resolve(Duration.ofMinutes(1), 20);

        assertEquals(Duration.ofMinutes(500), first.recentAttemptThreshold());
        assertEquals(Duration.ofMinutes(250), second.recentAttemptThreshold());
        assertEquals(2, supplierCalls.get());
    }

    private static final class MutableClock extends Clock {

        private Instant now;
        private final ZoneId zoneId;

        private MutableClock(Instant now, ZoneId zoneId) {
            this.now = now;
            this.zoneId = zoneId;
        }

        @Override
        public ZoneId getZone() {
            return zoneId;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }
}
