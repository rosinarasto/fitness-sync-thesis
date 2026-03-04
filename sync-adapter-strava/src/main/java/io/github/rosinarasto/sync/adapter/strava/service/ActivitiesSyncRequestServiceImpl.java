package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.api.ActivitiesSyncRequestService;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of {@link ActivitiesSyncRequestService}.
 */
@Service
public class ActivitiesSyncRequestServiceImpl implements ActivitiesSyncRequestService {

    private final ActivitiesSyncTaskService activitiesSyncTaskService;

    public ActivitiesSyncRequestServiceImpl(ActivitiesSyncTaskService activitiesSyncTaskService) {
        this.activitiesSyncTaskService = activitiesSyncTaskService;
    }

    @Override
    public void refreshActivities(int days, boolean isUpdate) {
        activitiesSyncTaskService.setManualBoost(days, isUpdate);
    }

    @Override
    public void refreshAthleteActivities(String athleteId, int days, boolean isUpdate) {
        activitiesSyncTaskService.setManualBoostForSubject(athleteId, days, isUpdate);
    }
}
