package io.github.rosinarasto.sync.core.orchestration.taskcomplexity;

import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * Class ActivitiesTaskComplexity.
 */
@Component
public class ActivitiesTaskComplexity implements TaskComplexity {

    private static final int HIGH_LOOKBACK_DAYS_THRESHOLD = 60;
    private static final int MEDIUM_LOOKBACK_DAYS_THRESHOLD = 30;

    private static final int HIGH_LOOKBACK_COST = 8;
    private static final int MEDIUM_LOOKBACK_COST = 6;
    private static final int LOW_LOOKBACK_COST = 4;

    private static final int UPDATE_MODE_COST = 2;

    private static final int STALE_FETCH_HOURS_THRESHOLD = 24;
    private static final int STALE_FETCH_COST = 1;

    private final Clock clock;

    private final ActivitiesSyncSettings settings;
    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    public ActivitiesTaskComplexity(
            Clock clock,
            ActivitiesSyncSettings settings,
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository
    ) {
        this.clock = clock;
        this.settings = settings;
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.ACTIVITIES;
    }

    /**
     * Calculates an estimate of how expensive the activities sync is for an athlete.
     * <p>
     * The cost is currently derived from configured lookback window (days), update mode, and time since last fetch.
     *
     * @param athleteId athlete id
     * @return cost estimate used by the orchestration layer
     */
    @Override
    public int calculate(Long athleteId) {
        var status = activitiesSyncTaskStatusRepository.findByAthleteId(athleteId).orElseThrow();

        int days = status.getOverrideDays() != null ? status.getOverrideDays() : settings.defaultDays();
        boolean isUpdate = status.getOverrideIsUpdate() != null ? status.getOverrideIsUpdate() : settings.defaultIsUpdate();

        int cost = 0;

        if (days > HIGH_LOOKBACK_DAYS_THRESHOLD) {
            cost += HIGH_LOOKBACK_COST;
        } else if (days > MEDIUM_LOOKBACK_DAYS_THRESHOLD) {
            cost += MEDIUM_LOOKBACK_COST;
        } else {
            cost += LOW_LOOKBACK_COST;
        }

        if (isUpdate) {
            cost += UPDATE_MODE_COST;
        }

        if (status.getFetchedUntil() != null) {
            long hoursSinceLastFetch = Duration.between(status.getFetchedUntil(), clock.instant()).toHours();
            if (hoursSinceLastFetch > STALE_FETCH_HOURS_THRESHOLD) {
                cost += STALE_FETCH_COST;
            }
        }

        return cost;
    }
}
