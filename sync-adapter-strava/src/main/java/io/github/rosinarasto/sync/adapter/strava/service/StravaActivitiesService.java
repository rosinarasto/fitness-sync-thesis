package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Internal service responsible for Strava activities reads.
 */
@Service
public class StravaActivitiesService {

    private static final int MAX_PAGES = 6;

    private final Logger logger = LoggerFactory.getLogger(StravaActivitiesService.class);

    private final StravaApiClient stravaApiClient;
    private final StravaActivityMapper activityMapper;

    public StravaActivitiesService(
            StravaApiClient stravaApiClient,
            StravaActivityMapper activityMapper
    ) {
        this.stravaApiClient = stravaApiClient;
        this.activityMapper = activityMapper;
    }

    /**
     * Returns Strava activity IDs for the given athlete for the last {@code days} days.
     */
    public List<String> getActivityIds(StravaTokenEntity stravaToken, int days) {
        List<String> allIds = new ArrayList<>();

        for (int page = 1; page <= MAX_PAGES; page++) {
            logger.info("Starting page {} for athlete {}, last {} days", page, stravaToken.getAthleteId(), days);

            var responses = stravaApiClient.getActivitiesForAthlete(stravaToken.getAccessToken(), page, days);

            Arrays.stream(responses)
                    .map(StravaActivitiesResponse::id)
                    .forEach(allIds::add);

            if (responses.length < stravaApiClient.getRecordsPerPage()) {
                break;
            }
        }

        return allIds;
    }

    /**
     * Fetches full details for all provided activity IDs and maps them to internal activity DTOs.
     */
    public List<StravaActivityDto> fetchActivities(StravaTokenEntity stravaToken, List<String> stravaActivityIds) {
        return stravaActivityIds.stream()
                .map((stravaActivityId) -> {
                    var activityResponse = stravaApiClient.fetchActivity(stravaToken.getAccessToken(), stravaActivityId);
                    return activityMapper.toDto(activityResponse);
                })
                .toList();
    }
}
