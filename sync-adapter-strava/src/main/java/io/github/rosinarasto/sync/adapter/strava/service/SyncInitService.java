package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Service responsible for sync init.
 */
@Service
public class SyncInitService {

    private final ActivitiesSyncTaskService activitiesSyncTaskService;
    private final WeightSyncTaskService weightSyncTaskService;

    public SyncInitService(
            ActivitiesSyncTaskService activitiesSyncTaskService,
            WeightSyncTaskService weightSyncTaskService
    ) {
        this.activitiesSyncTaskService = activitiesSyncTaskService;
        this.weightSyncTaskService = weightSyncTaskService;
    }

    /**
     * Initializes sync task status/config records for a newly connected athlete.
     *
     * @param athleteId athlete id
     */
    public void initSyncTaskStatuses(Long athleteId) {
        activitiesSyncTaskService.initActivitiesSyncTask(athleteId);
        weightSyncTaskService.initWeightSyncTask(athleteId);
    }
}
