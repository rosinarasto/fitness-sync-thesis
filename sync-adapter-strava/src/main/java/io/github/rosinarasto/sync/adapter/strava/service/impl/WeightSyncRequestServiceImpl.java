package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of {@link WeightSyncRequestService}.
 */
@Service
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
