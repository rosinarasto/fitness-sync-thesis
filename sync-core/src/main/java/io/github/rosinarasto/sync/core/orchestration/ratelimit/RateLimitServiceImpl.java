package io.github.rosinarasto.sync.core.orchestration.ratelimit;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.*;
import java.time.Duration;
import java.util.Optional;

/**
 * Default {@link RateLimitService} implementation based on the last received {@link RateLimitSnapshot}.
 */
public class RateLimitServiceImpl implements RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitServiceImpl.class);

    private static final long SHORT_WINDOW_SECONDS = 15L * 60L;

    private static final int DEFAULT_READ_SHORT_LIMIT = 100;
    private static final int DEFAULT_READ_LONG_LIMIT = 1000;

    private volatile RateLimitSnapshot lastSnapshot;

    private double shortBudgetCarry = 0.0;
    private double dailyBudgetCarry = 0.0;

    private final Clock clock;
    private final int safetyBuffer;

    public RateLimitServiceImpl(Clock clock, RateLimitSettings settings) {
        this.clock = clock;
        this.safetyBuffer = Math.max(0, settings.safetyBuffer());
    }

    public synchronized void update(RateLimitSnapshot rateLimitSnapshot) {
        if (lastSnapshot != null && lastSnapshot.receivedAt().isAfter(rateLimitSnapshot.receivedAt())) {
            log.debug(
                    "Ignoring stale rate limit snapshot receivedAt={} (current receivedAt={})",
                    rateLimitSnapshot.receivedAt(),
                    lastSnapshot.receivedAt()
            );
            return;
        }

        this.lastSnapshot = rateLimitSnapshot;
        log.debug("Rate limit snapshot updated: {}", rateLimitSnapshot);
    }

    public synchronized int allowedFor(Duration horizon) {
        RateLimitWindow window = findActiveWindow().orElseGet(this::computeDefaultReadWindow);

        Duration effectiveHorizon = horizon == null ? Duration.ZERO : horizon;

        int allowed = allowedFor(window, effectiveHorizon);
        log.debug(
                "allowedFor horizon={} -> allowed={} (short {}/{}, long {}/{})",
                effectiveHorizon,
                allowed,
                window.shortUsage(),
                window.shortLimit(),
                window.longUsage(),
                window.longLimit()
        );
        return allowed;
    }

    private int allowedFor(RateLimitWindow window, Duration horizon) {
        Duration untilDailyReset = computeUntilEndOfUtcDay();
        long secondsUntilDailyReset = Math.max(1, untilDailyReset.getSeconds());

        long horizonSeconds = Math.max(0, horizon.getSeconds());

        int shortRemaining = Math.max(0, window.shortLimit() - window.shortUsage());
        int dailyRemaining = Math.max(0, window.longLimit() - window.longUsage());

        shortRemaining = Math.max(0, shortRemaining - safetyBuffer);
        dailyRemaining = Math.max(0, dailyRemaining - safetyBuffer);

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

    private Duration computeUntilEndOfUtcDay() {
        ZonedDateTime nowUtc = clock.instant().atZone(ZoneOffset.UTC);
        ZonedDateTime endOfDayUtc = nowUtc.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        return Duration.between(nowUtc, endOfDayUtc);
    }

    /**
     * Fallback window used when we don't have a valid (i.e. today's UTC) snapshot.
     * <p>
     * Limits stay as-is, but the daily usage is synthesized so that the remaining daily budget
     * is proportional to the remaining time until the end of the current UTC day.
     */
    private RateLimitWindow computeDefaultReadWindow() {
        int dailyUsage = computeSyntheticDailyUsage(DEFAULT_READ_LONG_LIMIT);
        int dailyRemaining = Math.max(0, DEFAULT_READ_LONG_LIMIT - dailyUsage);

        // Ensure short-term cap never exceeds the remaining daily budget.
        int shortLimit = Math.min(DEFAULT_READ_SHORT_LIMIT, dailyRemaining);

        return new RateLimitWindow(shortLimit, DEFAULT_READ_LONG_LIMIT, 0, dailyUsage);
    }

    private int computeSyntheticDailyUsage(int dailyLimit) {
        long secondsUntilDailyReset = Math.max(0, computeUntilEndOfUtcDay().getSeconds());
        long secondsInDay = Duration.ofDays(1).getSeconds();

        int syntheticRemaining = (int) Math.floor(((double) dailyLimit) * ((double) secondsUntilDailyReset) / ((double) secondsInDay));
        syntheticRemaining = Math.max(0, Math.min(dailyLimit, syntheticRemaining));

        return dailyLimit - syntheticRemaining;
    }
}
