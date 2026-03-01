package io.github.rosinarasto.sync.adapter.strava.gateway;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.StravaAthleteWeightDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Gateway for interacting with strava.
 */
@Component
public class StravaGateway {

    private static final int MAX_PAGES = 6;

    private final Logger logger = LoggerFactory.getLogger(StravaGateway.class);

    private final StravaApiClient stravaApiClient;
    private final StravaAuthClient stravaAuthClient;

    public StravaGateway(
            StravaApiClient stravaApiClient,
            StravaAuthClient stravaAuthClient
    ) {
        this.stravaApiClient = stravaApiClient;
        this.stravaAuthClient = stravaAuthClient;
    }

    /**
     * Refreshes the access token values in the given entity (in-memory).
     * <p>
     * Callers are responsible for persisting the updated entity.
     *
     * @param stravaToken persisted token entity to refresh
     */
    public void refreshAccessToken(StravaTokenEntity stravaToken) {
        var tokenResponse = stravaAuthClient.refreshToken(stravaToken.getRefreshToken());

        stravaToken.setAccessExpiration(Instant.ofEpochSecond(Long.parseLong(tokenResponse.expiresAt())));
        stravaToken.setAccessToken(tokenResponse.accessToken());
        stravaToken.setRefreshToken(tokenResponse.refreshToken());
    }

    /**
     * Fetches athlete weight from Strava and converts it into internal DTO.
     *
     * @param stravaToken token entity containing athlete id and access token
     * @return weight DTO for the athlete
     */
    public StravaAthleteWeightDto fetchAthleteWeight(StravaTokenEntity stravaToken) {
        var stravaAthleteResponse = stravaApiClient.fetchAthleteWeight(stravaToken.getAccessToken());

        return new StravaAthleteWeightDto(stravaToken.getAthleteId(), stravaAthleteResponse.weight(), LocalDate.now());
    }


    /**
     * Returns Strava activity IDs for the given athlete for the last {@code days} days.
     * <p>
     * This method pages through Strava API results until the last page is reached or a hard maximum number of pages is
     * exceeded.
     *
     * @param stravaToken token entity containing athlete id and access token
     * @param days        how many days back to look
     * @return list of activity IDs
     */
    public List<String> getActivityIds(StravaTokenEntity stravaToken, int days) {
        List<String> allIds = new ArrayList<>();

        for (int page = 1; page <= MAX_PAGES; page++) {
            logger.info("Starting page {} for athlete {}, last {} days", page, stravaToken.getAthleteId(), days);

            var responses = stravaApiClient.getActivitiesForAthlete(stravaToken.getAccessToken(), page, days);

            Arrays.stream(responses)
                    .map(StravaActivitiesResponse::id)
                    .forEach(allIds::add);

            if (responses.length < stravaApiClient.getRecordsPerPage())
                break;
        }

        return allIds;
    }

    /**
     * Fetches full details for all provided activity IDs and maps them to internal activity DTOs.
     *
     * @param stravaToken       token entity containing access token
     * @param stravaActivityIds list of Strava activity IDs
     * @return list of mapped activity DTOs
     */
    public List<ActivityDto> fetchActivities(StravaTokenEntity stravaToken, List<String> stravaActivityIds) {
        return stravaActivityIds.stream()
                .map((stravaActivityId) -> {
                    var activityResponse = stravaApiClient.fetchActivity(stravaToken.getAccessToken(), stravaActivityId);

                    return new ActivityDto(
                            activityResponse.id(),
                            parseStartDate(activityResponse.startDate()),
                            activityResponse.calories() == null ? 0.0 : activityResponse.calories(),
                            activityResponse.distance(),
                            activityResponse.totalElevationGain(),
                            activityResponse.maxSpeed(),
                            activityResponse.averageSpeed(),
                            activityResponse.elapsedTime(),
                            activityResponse.sportType()
                    );
                })
                .toList();
    }

    private Instant parseStartDate(String startDate) {
        if (startDate == null || startDate.isBlank()) {
            return null;
        }

        try {
            return Instant.parse(startDate);
        } catch (DateTimeParseException e) {
            logger.warn("Cannot parse Strava activity start_date='{}'", startDate, e);
            return null;
        }
    }
}
