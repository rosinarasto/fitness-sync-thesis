package io.github.rosinarasto.sync.experiment;

import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

final class ExperimentConfig {

    private ExperimentConfig() {
    }

    static final Instant START_AT = Instant.parse("2026-01-01T00:00:00Z");
    static final int POPULATION_DAYS = 28;
    static final int SYNC_START_OFFSET_DAYS = 14;
    static final int RUNTIME_DAYS = 14;
    static final Instant SYNC_START_AT = START_AT.plus(Duration.ofDays(SYNC_START_OFFSET_DAYS));
    static final Duration EXPERIMENT_DURATION = Duration.ofDays(RUNTIME_DAYS);
    static final Duration ACTIVITY_FRESHNESS_SLA = Duration.ofHours(24);
    static final Duration COLD_START_JITTER_WINDOW = Duration.ofHours(24);
    static final Duration FIRST_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(6);
    static final Duration SECOND_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(24);
    static final Duration REPEATED_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(72);
    static final Duration CORE_TICK_INTERVAL = Duration.ofMinutes(1);
    static final Duration NAIVE_TICK_INTERVAL = Duration.ofHours(1);
    static final int STRAVA_READ_SHORT_LIMIT = 100;
    static final int STRAVA_READ_DAILY_LIMIT = 1_000;
    static final int NAIVE_ESTIMATED_REQUESTS_PER_ATHLETE = 2;
    static final int SIMULATED_ACTIVITIES_PER_PAGE = 200;
    static final Duration NAIVE_LOOK_BACK_WINDOW = ActivitiesSyncSettings.defaults().defaultLookBackWindow();
    static final List<Integer> ATHLETE_COUNTS = List.of(10, 50, 100, 250, 500, 1000, 2000, 5000, 10000);
    static final List<ActivityPattern> ACTIVITY_PATTERNS = List.of(
            ActivityPattern.UNIFORM_DAY,
            ActivityPattern.MORNING_PEAK,
            ActivityPattern.EVENING_PEAK,
            ActivityPattern.TWO_PEAKS
    );
}
