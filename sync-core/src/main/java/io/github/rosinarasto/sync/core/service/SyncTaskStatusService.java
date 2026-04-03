package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayList;
import java.util.List;

/**
 * Service providing access to sync task statuses across all task types.
 */
public class SyncTaskStatusService {

    private static final Logger log = LoggerFactory.getLogger(SyncTaskStatusService.class);

    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;
    private final WeightSyncTaskStatusRepository weightSyncTaskStatusRepository;

    public SyncTaskStatusService(
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository,
            WeightSyncTaskStatusRepository weightSyncTaskStatusRepository
    ) {
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
        this.weightSyncTaskStatusRepository = weightSyncTaskStatusRepository;
    }

    public List<SyncTaskStatusBaseEntity> getAllNonBlockedTasks() {
        var all = new ArrayList<SyncTaskStatusBaseEntity>();
        var activities = activitiesSyncTaskStatusRepository.findAllNonBlocked();
        var weights = weightSyncTaskStatusRepository.findAllNonBlockedBoosted();

        all.addAll(activities);
        all.addAll(weights);

        log.debug("Loaded non-blocked task statuses: activities={}, weight={}, total={}", activities.size(), weights.size(), all.size());
        return all;
    }

    public long countAllNonBlockedTasks() {
        long activities = activitiesSyncTaskStatusRepository.countNonBlocked();
        long weights = weightSyncTaskStatusRepository.countNonBlockedBoosted();
        long total = activities + weights;

        log.debug("Counted non-blocked task statuses: activities={}, weight={}, total={}", activities, weights, total);
        return total;
    }
}
