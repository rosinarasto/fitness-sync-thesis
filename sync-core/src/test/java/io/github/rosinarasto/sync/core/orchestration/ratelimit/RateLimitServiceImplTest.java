package io.github.rosinarasto.sync.core.orchestration.ratelimit;

import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RateLimitServiceImplTest {

    private static final Instant MIDNIGHT = Instant.parse("2026-02-23T00:00:00Z");
    private static final Instant NOON = Instant.parse("2026-02-23T12:00:00Z");
    private static final RateLimitSettings DEFAULT_SETTINGS = new RateLimitSettings(3);

    @Test
    void allowedFor_defaultsWhenNoSnapshot() {
        var service = new RateLimitServiceImpl(Clock.fixed(MIDNIGHT, ZoneOffset.UTC), DEFAULT_SETTINGS);
        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void allowedFor_accumulatesFractionalBudgetAcrossTicks() {
        var service = new RateLimitServiceImpl(Clock.fixed(MIDNIGHT, ZoneOffset.UTC), DEFAULT_SETTINGS);

        // Default read window:
        // - short limit capped at 100
        // - long limit 1000
        // - daily usage is relative to remaining time until end-of-UTC-day
        // At midnight, usage is 0 and daily dominates at 1000/day => ~0.69 requests/min,
        // so after 2 minutes we should allow 1.
        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
        assertEquals(1, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void allowedFor_defaultsAreTimeRelativeToEndOfUtcDay() {
        // At noon UTC we have half the day remaining => synthetic daily remaining should be ~500.
        // This should increase per-minute allowance compared to midnight.
        var service = new RateLimitServiceImpl(Clock.fixed(NOON, ZoneOffset.UTC), DEFAULT_SETTINGS);

        // 500 remaining over 12h => ~0.694 requests/min, so after 2 minutes we should allow 1.
        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
        assertEquals(1, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void update_ignoresOlderSnapshot() {
        Instant now = Instant.parse("2026-02-23T10:00:00Z");
        var service = new RateLimitServiceImpl(Clock.fixed(now, ZoneOffset.UTC), DEFAULT_SETTINGS);

        // newer snapshot: no remaining short-term quota => allowedNow should be 0
        var newer = new RateLimitSnapshot(
                Optional.of(new RateLimitWindow(100, 1000, 0, 0)),
                Optional.of(new RateLimitWindow(10, 1000, 10, 0)),
                now
        );

        // older snapshot: has plenty of remaining quota, but must be ignored
        var older = new RateLimitSnapshot(
                Optional.of(new RateLimitWindow(100, 1000, 0, 0)),
                Optional.of(new RateLimitWindow(100, 1000, 0, 0)),
                now.minusSeconds(60)
        );

        service.update(newer);
        service.update(older);

        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void allowedNow_isNeverNegative_whenBelowSafetyBuffer() {
        Instant now = Instant.parse("2026-02-23T10:00:00Z");
        var service = new RateLimitServiceImpl(Clock.fixed(now, ZoneOffset.UTC), DEFAULT_SETTINGS);

        var snapshot = new RateLimitSnapshot(
                Optional.of(new RateLimitWindow(100, 1000, 0, 0)),
                Optional.of(new RateLimitWindow(3, 1000, 0, 0)),
                now
        );
        service.update(snapshot);

        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void allowedNow_resetsToDefaultIfSnapshotIsFromDifferentUtcDay() {
        Instant now = Instant.parse("2026-02-23T10:00:00Z");
        var service = new RateLimitServiceImpl(Clock.fixed(MIDNIGHT, ZoneOffset.UTC), DEFAULT_SETTINGS);

        var snapshotYesterday = new RateLimitSnapshot(
                Optional.of(new RateLimitWindow(100, 1000, 0, 0)),
                Optional.of(new RateLimitWindow(100, 1000, 0, 0)),
                now.minus(Duration.ofHours(36))
        );
        service.update(snapshotYesterday);

        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void allowedNow_defaultsWhenSnapshotHasNoWindows() {
        Instant now = Instant.parse("2026-02-23T10:00:00Z");
        var service = new RateLimitServiceImpl(Clock.fixed(MIDNIGHT, ZoneOffset.UTC), DEFAULT_SETTINGS);

        service.update(new RateLimitSnapshot(Optional.empty(), Optional.empty(), now));

        assertEquals(0, service.allowedFor(Duration.ofSeconds(60)));
    }

    @Test
    void allowedFor_appliesSafetyBufferToSnapshotQuota() {
        Instant now = Instant.parse("2026-02-23T10:00:00Z");
        var service = new RateLimitServiceImpl(Clock.fixed(now, ZoneOffset.UTC), new RateLimitSettings(5));

        service.update(new RateLimitSnapshot(
                Optional.empty(),
                Optional.of(new RateLimitWindow(10, 1000, 0, 0)),
                now
        ));

        assertEquals(5, service.allowedFor(Duration.ZERO));
    }
}
