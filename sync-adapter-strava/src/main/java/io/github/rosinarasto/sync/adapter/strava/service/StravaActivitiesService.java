package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.time.Instant;

/**
 * Internal service responsible for Strava activities reads.
 */
public class StravaActivitiesService {

    private final Logger logger = LoggerFactory.getLogger(StravaActivitiesService.class);

    private final StravaApiClient stravaApiClient;
    private final StravaActivityMapper activityMapper;
    private final StravaPagingProperties pagingProperties;
    private final StravaTokenValidator stravaTokenValidator;
    private final StravaRequestValidator stravaRequestValidator;

    public StravaActivitiesService(
            StravaApiClient stravaApiClient,
            StravaActivityMapper activityMapper,
            StravaPagingProperties pagingProperties,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        this.stravaApiClient = stravaApiClient;
        this.activityMapper = activityMapper;
        this.pagingProperties = pagingProperties;
        this.stravaTokenValidator = stravaTokenValidator;
        this.stravaRequestValidator = stravaRequestValidator;
    }

    /**
     * Returns Strava activity IDs for the given athlete for the last {@code days} days.
     */
    public List<Long> getActivityIds(StravaTokenEntity stravaToken, int days, Instant fetchedUntil, boolean isUpdate) {
        stravaTokenValidator.validateTokenEntity(stravaToken);
        stravaRequestValidator.validateDays(days);
        // LinkedHashSet to keep stable order while removing duplicates.
        var allIds = new LinkedHashSet<Long>();

        for (int page = 1; page <= pagingProperties.maxPages(); page++) {
            logger.info("Starting page {} for athlete {}, last {} days", page, stravaToken.getAthleteId(), days);

            var responses = stravaApiClient.getActivitiesForAthlete(
                    stravaToken.getAccessToken(),
                    page,
                    days,
                    fetchedUntil,
                    isUpdate
            );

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
    public List<StravaActivityDto> fetchActivities(StravaTokenEntity stravaToken, List<Long> stravaActivityIds) {
        stravaTokenValidator.validateTokenEntity(stravaToken);
        if (stravaActivityIds == null || stravaActivityIds.isEmpty()) {
            return List.of();
        }
        return stravaActivityIds.stream()
                .filter(this::hasValidActivityId)
                .map((stravaActivityId) -> {
                    var activityResponse = stravaApiClient.fetchActivity(stravaToken.getAccessToken(), stravaActivityId);
                    return activityMapper.toDto(activityResponse);
                })
                .toList();
    }

    private boolean hasValidActivityId(Long activityId) {
        try {
            stravaRequestValidator.validateActivityId(activityId);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
