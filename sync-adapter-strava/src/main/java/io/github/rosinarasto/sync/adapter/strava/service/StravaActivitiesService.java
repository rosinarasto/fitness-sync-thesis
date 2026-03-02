package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Internal service responsible for Strava activities reads.
 */
@Service
public class StravaActivitiesService {

    private final Logger logger = LoggerFactory.getLogger(StravaActivitiesService.class);

    private final StravaApiClient stravaApiClient;
    private final StravaActivityMapper activityMapper;
    private final StravaPagingProperties pagingProperties;

    public StravaActivitiesService(
            StravaApiClient stravaApiClient,
            StravaActivityMapper activityMapper,
            StravaPagingProperties pagingProperties
    ) {
        this.stravaApiClient = stravaApiClient;
        this.activityMapper = activityMapper;
        this.pagingProperties = pagingProperties;
    }

    /**
     * Returns Strava activity IDs for the given athlete for the last {@code days} days.
     */
    public List<String> getActivityIds(StravaTokenEntity stravaToken, int days) {
        // LinkedHashSet to keep stable order while removing duplicates.
        var allIds = new LinkedHashSet<String>();

        for (int page = 1; page <= pagingProperties.maxPages(); page++) {
            logger.info("Starting page {} for athlete {}, last {} days", page, stravaToken.getAthleteId(), days);

            var responses = stravaApiClient.getActivitiesForAthlete(stravaToken.getAccessToken(), page, days);

            Arrays.stream(responses)
                    .map(StravaActivitiesResponse::id)
                    .forEach(allIds::add);

            if (responses.length < pagingProperties.recordsPerPage()) {
                break;
            }
        }

        return List.copyOf(allIds);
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
