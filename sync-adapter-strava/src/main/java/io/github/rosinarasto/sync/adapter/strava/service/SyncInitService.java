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
     * @param subjectId athlete/subject id
     */
    public void initSyncTaskStatuses(String subjectId) {
        activitiesSyncTaskService.initActivitiesSyncTask(subjectId);
        weightSyncTaskService.initWeightSyncTask(subjectId);
    }
}
