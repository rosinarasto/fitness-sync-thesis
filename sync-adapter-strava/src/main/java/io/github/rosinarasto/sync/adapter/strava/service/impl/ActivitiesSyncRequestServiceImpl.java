package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.api.ActivitiesSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of {@link ActivitiesSyncRequestService}.
 */
@Service
public class ActivitiesSyncRequestServiceImpl implements ActivitiesSyncRequestService {

    private final ActivitiesSyncTaskService activitiesSyncTaskService;
    private final StravaTokenLookupService stravaTokenLookupService;
    private final StravaRequestValidator stravaRequestValidator;

    public ActivitiesSyncRequestServiceImpl(
            ActivitiesSyncTaskService activitiesSyncTaskService,
            StravaTokenLookupService stravaTokenLookupService,
            StravaRequestValidator stravaRequestValidator
    ) {
        this.activitiesSyncTaskService = activitiesSyncTaskService;
        this.stravaTokenLookupService = stravaTokenLookupService;
        this.stravaRequestValidator = stravaRequestValidator;
    }

    @Override
    public void refreshActivities(int days, boolean isUpdate) {
        stravaRequestValidator.validateDays(days);
        activitiesSyncTaskService.setManualBoost(days, isUpdate);
    }

    @Override
    public void refreshAthleteActivities(Long athleteId, int days, boolean isUpdate) {
        stravaTokenLookupService.assertAthleteExists(athleteId);
        stravaRequestValidator.validateDays(days);
        activitiesSyncTaskService.setManualBoostForAthlete(athleteId, days, isUpdate);
    }
}
