package io.github.rosinarasto.sync.core.orchestration.ratelimit;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/**
 * Default {@link RateLimitService} implementation based on the last received {@link RateLimitSnapshot}.
 */
@Component
public class RateLimitServiceImpl implements RateLimitService {

    private volatile RateLimitSnapshot lastSnapshot;
    
    private final Clock clock;

    private final RateLimitSettings settings;

    public RateLimitServiceImpl(Clock clock, RateLimitSettings settings) {
        this.clock = clock;
        this.settings = settings;
    }

    public void update(RateLimitSnapshot rateLimitSnapshot) {
        if (lastSnapshot != null && lastSnapshot.receivedAt().isAfter(rateLimitSnapshot.receivedAt())) {
            return;
        }

        this.lastSnapshot = rateLimitSnapshot;
    }

    public int allowedNow() {
        if (lastSnapshot == null) {
            return Math.max(0, settings.defaultInitialQuota());
        }

        LocalDate snapshotDayUtc = lastSnapshot.receivedAt().atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate todayUtc = clock.instant().atZone(ZoneOffset.UTC).toLocalDate();
        if (!snapshotDayUtc.equals(todayUtc)) {
            return Math.max(0, settings.defaultInitialQuota());
        }

        var untilDailyReset = computeUntilEndOfUtcDay();
        var ticksRemainingToday = Math.max(1, (int) (untilDailyReset.toMinutes() / 60));
        var shortTermRemaining = lastSnapshot.read().shortLimit() - lastSnapshot.read().shortUsage();

        int maxNow = Math.max(0, shortTermRemaining - settings.safetyBuffer());

        int base = Math.min(maxNow,
                Math.max(0, (lastSnapshot.read().longLimit() - settings.dailyReserve()) / ticksRemainingToday));

        double resetProximity = 1.0 - ((double) untilDailyReset.toMinutes() / (24 * 60));

        int boost = (int) ((shortTermRemaining - base) * resetProximity);

        return Math.max(0, Math.min(base + boost, maxNow));
    }

    private Duration computeUntilEndOfUtcDay() {
        ZonedDateTime nowUtc = clock.instant().atZone(ZoneOffset.UTC);
        ZonedDateTime endOfDayUtc = nowUtc.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        return Duration.between(nowUtc, endOfDayUtc);
    }
}
