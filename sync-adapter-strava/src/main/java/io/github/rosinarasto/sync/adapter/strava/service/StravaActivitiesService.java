package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.util.IsoDateTimes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Internal service responsible for Strava activities reads.
 */
public class StravaActivitiesService {

    private static final Logger log = LoggerFactory.getLogger(StravaActivitiesService.class);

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
     * Returns a single page of Strava activity IDs for the given athlete.
     * <p>
     * This method performs exactly one Strava API call.
     */
    public ActivityIdPage getActivityIds(
            StravaTokenEntity stravaToken,
            int page,
            Duration lookBackWindow,
            Instant fetchedUntil,
            boolean isUpdate
    ) {
        stravaTokenValidator.validateTokenEntity(stravaToken);
        stravaRequestValidator.validatePageNumber(page);
        stravaRequestValidator.validateLookBackWindow(lookBackWindow);

        var responses = stravaApiClient.getActivitiesForAthlete(
                stravaToken.getAccessToken(),
                page,
                lookBackWindow,
                fetchedUntil,
                isUpdate
        );

        List<Long> ids = Arrays.stream(responses)
                .map(StravaActivitiesResponse::id)
                .toList();
        Instant maxStartDate = Arrays.stream(responses)
                .map(StravaActivitiesResponse::startDate)
                .map(IsoDateTimes::parseInstantOrNull)
                .filter(java.util.Objects::nonNull)
                .max(Instant::compareTo)
                .orElse(null);

        boolean lastPage = responses.length < pagingProperties.recordsPerPage();
        return new ActivityIdPage(ids, maxStartDate, lastPage);
    }

    /**
     * Fetches full details for a single activity ID and maps it to an internal activity DTO.
     * <p>
     * This method performs exactly one Strava API call.
     */
    public StravaActivityDto fetchActivity(StravaTokenEntity stravaToken, long stravaActivityId) {
        stravaTokenValidator.validateTokenEntity(stravaToken);
        stravaRequestValidator.validateActivityId(stravaActivityId);

        var activityResponse = stravaApiClient.fetchActivity(stravaToken.getAccessToken(), stravaActivityId);
        return activityMapper.toDto(activityResponse);
    }
}
