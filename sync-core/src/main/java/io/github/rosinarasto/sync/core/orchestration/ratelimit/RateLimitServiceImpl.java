package io.github.rosinarasto.sync.core.orchestration.ratelimit;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import java.time.*;
import java.time.Duration;
import java.util.Optional;

/**
 * Default {@link RateLimitService} implementation based on the last received {@link RateLimitSnapshot}.
 */
public class RateLimitServiceImpl implements RateLimitService {

    private static final long SHORT_WINDOW_SECONDS = 15L * 60L;

    private static final RateLimitWindow DEFAULT_READ_WINDOW = new RateLimitWindow(100, 1000, 0, 0);

    private static final RateLimitWindow DEFAULT_GENERAL_WINDOW = new RateLimitWindow(200, 2000, 0, 0);

    private volatile RateLimitSnapshot lastSnapshot;

    private double shortBudgetCarry = 0.0;

    private double dailyBudgetCarry = 0.0;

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

    public int allowedFor(Duration horizon) {
        RateLimitWindow window = findActiveWindow().orElse(DEFAULT_READ_WINDOW);

        Duration effectiveHorizon = horizon == null ? Duration.ZERO : horizon;

        return allowedFor(window, effectiveHorizon);
    }

    private int allowedFor(RateLimitWindow window, Duration horizon) {
        Duration untilDailyReset = computeUntilEndOfUtcDay();
        long secondsUntilDailyReset = Math.max(1, untilDailyReset.getSeconds());

        long horizonSeconds = Math.max(0, horizon.getSeconds());

        int shortRemaining = Math.max(0, window.shortLimit() - window.shortUsage() - settings.safetyBuffer());
        int dailyRemaining = Math.max(0, window.longLimit() - window.longUsage() - settings.dailyReserve());

        if (horizonSeconds <= 0) {
            return Math.max(0, Math.min(shortRemaining, dailyRemaining));
        }

        shortBudgetCarry = Math.min(shortBudgetCarry, shortRemaining);
        dailyBudgetCarry = Math.min(dailyBudgetCarry, dailyRemaining);

        shortBudgetCarry += ((double) shortRemaining) * ((double) horizonSeconds) / ((double) SHORT_WINDOW_SECONDS);
        dailyBudgetCarry += ((double) dailyRemaining) * ((double) horizonSeconds) / ((double) secondsUntilDailyReset);

        int allowed = (int) Math.floor(Math.min(shortBudgetCarry, dailyBudgetCarry));
        allowed = Math.max(0, Math.min(allowed, Math.min(shortRemaining, dailyRemaining)));

        shortBudgetCarry -= allowed;
        dailyBudgetCarry -= allowed;

        return allowed;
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
