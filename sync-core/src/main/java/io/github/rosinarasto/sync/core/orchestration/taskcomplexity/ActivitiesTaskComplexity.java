package io.github.rosinarasto.sync.core.orchestration.taskcomplexity;

import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncConfigRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Class ActivitiesTaskComplexity.
 */
@Component
public class ActivitiesTaskComplexity implements TaskComplexity {

    private final ActivitiesSyncConfigRepository activitiesSyncConfigRepository;

    public ActivitiesTaskComplexity(
            ActivitiesSyncConfigRepository activitiesSyncConfigRepository
    ) {
        this.activitiesSyncConfigRepository = activitiesSyncConfigRepository;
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
     * @param subjectId athlete/subject id
     * @return cost estimate used by the orchestration layer
     */
    @Override
    public int calculate(String subjectId) {
        var params = activitiesSyncConfigRepository.findById(subjectId).orElseThrow();

        int cost = 0;

        if (params.getDays() > 60) {
            cost += 8;
        } else if (params.getDays() > 30) {
            cost += 6;
        } else {
            cost += 4;
        }

        if (params.isUpdate()) {
            cost += 2;
        }

        if (params.getFetchedUntil() != null) {
            long hoursSinceLastFetch = Duration.between(params.getFetchedUntil(), Instant.now()).toHours();
            if (hoursSinceLastFetch > 24) {
                cost += 1;
            }
        }

        return cost;
    }
}
