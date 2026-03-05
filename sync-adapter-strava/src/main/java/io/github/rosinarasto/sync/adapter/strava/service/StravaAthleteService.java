package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaWeightMapper;

import java.time.Clock;

/**
 * Internal service responsible for Strava athlete/profile reads.
 */
public class StravaAthleteService {

    private final StravaApiClient stravaApiClient;
    private final StravaWeightMapper weightMapper;
    private final Clock clock;

    public StravaAthleteService(
            StravaApiClient stravaApiClient,
            StravaWeightMapper weightMapper,
            Clock clock
    ) {
        this.stravaApiClient = stravaApiClient;
        this.weightMapper = weightMapper;
        this.clock = clock;
    }

    public StravaAthleteWeightDto fetchAthleteWeight(StravaTokenEntity stravaToken) {
        var response = stravaApiClient.fetchAthleteWeight(stravaToken.getAccessToken());
        return weightMapper.toDto(stravaToken.getAthleteId(), response, clock);
    }
}
