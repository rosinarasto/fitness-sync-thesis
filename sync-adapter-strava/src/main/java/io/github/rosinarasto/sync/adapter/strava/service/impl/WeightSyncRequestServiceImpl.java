package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;

/**
 * Default implementation of {@link WeightSyncRequestService}.
 */
public class WeightSyncRequestServiceImpl implements WeightSyncRequestService {

    private final WeightSyncTaskService weightSyncTaskService;
    private final StravaTokenLookupService stravaTokenLookupService;

    public WeightSyncRequestServiceImpl(
            WeightSyncTaskService weightSyncTaskService,
            StravaTokenLookupService stravaTokenLookupService
    ) {
        this.weightSyncTaskService = weightSyncTaskService;
        this.stravaTokenLookupService = stravaTokenLookupService;
    }

    @Override
    public void refreshWeights() {
        weightSyncTaskService.setManualBoost();
    }

    @Override
    public void refreshAthleteWeight(Long athleteId) {
        stravaTokenLookupService.assertAthleteExists(athleteId);
        weightSyncTaskService.setManualBoostForAthlete(athleteId);
    }
}
