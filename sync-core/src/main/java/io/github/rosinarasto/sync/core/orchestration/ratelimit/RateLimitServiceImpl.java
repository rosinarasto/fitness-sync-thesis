package io.github.rosinarasto.sync.core.orchestration.ratelimit;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import jakarta.persistence.criteria.CriteriaBuilder;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.Optional;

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
        return findActiveWindow()
                .map(this::allowedNow)
                .orElseGet(this::defaultQuota);
    }

    private int allowedNow(RateLimitWindow window) {
        Duration untilDailyReset = computeUntilEndOfUtcDay();
        int ticksRemainingToday = Math.max(1, (int) (untilDailyReset.toMinutes() / 60));

        int shortTermRemaining = window.shortLimit() - window.shortUsage();
        int maxNow = Math.max(0, shortTermRemaining - settings.safetyBuffer());

        int base = Math.min(
                maxNow,
                Math.max(0, (window.longLimit() - settings.dailyReserve()) / ticksRemainingToday)
        );

        double resetProximity = 1.0 - ((double) untilDailyReset.toMinutes() / (24 * 60));
        int boost = (int) ((shortTermRemaining - base) * resetProximity);

        return Math.max(0, Math.min(base + boost, maxNow));
    }

    private Optional<RateLimitWindow> findActiveWindow() {
        if (lastSnapshot == null) {
            return Optional.empty();
        }

        if (!isFromTodayUtc(lastSnapshot)) {
            return Optional.empty();
        }

        return lastSnapshot.bestAvailableWindow();
    }

    private boolean isFromTodayUtc(RateLimitSnapshot snapshot) {
        LocalDate snapshotDayUtc = snapshot.receivedAt().atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate todayUtc = clock.instant().atZone(ZoneOffset.UTC).toLocalDate();
        return snapshotDayUtc.equals(todayUtc);
    }

    private int defaultQuota() {
        return Math.max(0, settings.defaultInitialQuota());
    }

    private Duration computeUntilEndOfUtcDay() {
        ZonedDateTime nowUtc = clock.instant().atZone(ZoneOffset.UTC);
        ZonedDateTime endOfDayUtc = nowUtc.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        return Duration.between(nowUtc, endOfDayUtc);
    }
}
