package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAthleteWeightResponse;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.client.request.StravaRequestFactory;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;

/**
 * HTTP client for strava api endpoints.
 */
@Component
public class StravaApiClient {

    private static final String STRAVA_ACTIVITIES_URL = "https://www.strava.com/api/v3/activities";
    private static final String STRAVA_ATHLETE_URL = "https://www.strava.com/api/v3/athlete";

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    private final StravaRequestFactory requestFactory;

    private final Clock clock;

    private final StravaPagingProperties pagingProperties;
    private final StravaTokenValidator stravaTokenValidator;
    private final StravaRequestValidator stravaRequestValidator;

    public StravaApiClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            StravaRequestFactory requestFactory,
            Clock clock,
            StravaPagingProperties pagingProperties,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
        this.requestFactory = requestFactory;
        this.clock = clock;
        this.pagingProperties = pagingProperties;
        this.stravaTokenValidator = stravaTokenValidator;
        this.stravaRequestValidator = stravaRequestValidator;
    }

    /**
     * Fetches a page of activity IDs for the authenticated athlete.
     *
     * @param accessToken Strava OAuth access token
     * @param pageNumber  page number to request (1-based)
     * @param days        how many days back to look
     * @return array of activity stubs (containing at least the activity ID)
     */
    public StravaActivitiesResponse[] getActivitiesForAthlete(String accessToken, int pageNumber, int days) {
        stravaTokenValidator.validateAccessToken(accessToken);
        stravaRequestValidator.validatePageNumber(pageNumber);
        stravaRequestValidator.validateDays(days);
        HttpRequest activitiesRequest = requestFactory.authorizedGet(accessToken, getStravaActivityRequestUri(pageNumber, days));

        var response = jsonMapper.mapJsonToObject(
                httpService.sendRequestAndParseRawResponse(activitiesRequest), StravaActivitiesResponse[].class);

        return response.orElseThrow(() -> new PermanentApiException("Failed to parse athlete activities response from Strava."));
    }

    /**
     * Fetches full activity detail for a specific activity ID.
     *
     * @param accessToken Strava OAuth access token
     * @param id          Strava activity ID
     * @return activity details returned by Strava
     */
    public StravaActivityResponse fetchActivity(String accessToken, Long id) {
        stravaTokenValidator.validateAccessToken(accessToken);
        stravaRequestValidator.validateActivityId(id);
        HttpRequest activitiesRequest = requestFactory.authorizedGet(accessToken, URI.create(STRAVA_ACTIVITIES_URL + "/" + id));

        var response = jsonMapper.mapJsonToObject(
                httpService.sendRequestAndParseRawResponse(activitiesRequest), StravaActivityResponse.class
        );

        return response.orElseThrow(() -> new PermanentApiException("Failed to parse activity response from Strava."));
    }

    /**
     * Fetches current athlete profile information used by this application (currently weight).
     *
     * @param accessToken Strava OAuth access token
     * @return athlete response returned by Strava
     */
    public StravaAthleteWeightResponse fetchAthleteWeight(String accessToken) {
        stravaTokenValidator.validateAccessToken(accessToken);
        HttpRequest athleteRequest = requestFactory.authorizedGet(accessToken, URI.create(STRAVA_ATHLETE_URL));

        var response = jsonMapper.mapJsonToObject(
                httpService.sendRequestAndParseRawResponse(athleteRequest), StravaAthleteWeightResponse.class
        );

        return response.orElseThrow(() -> new PermanentApiException("Failed to parse athlete response from Strava."));

    }

    private URI getStravaActivityRequestUri(int pageNumber, int days) {
        long before = clock.instant().getEpochSecond();
        long after = clock.instant().minus(Duration.ofDays(days)).getEpochSecond();

        return requestFactory.buildUri(
                STRAVA_ACTIVITIES_URL,
                Map.of(
                        "per_page", String.valueOf(getRecordsPerPage()),
                        "page", String.valueOf(pageNumber),
                        "after", String.valueOf(after),
                        "before", String.valueOf(before)
                )
        );
    }

    public int getRecordsPerPage() {
        return pagingProperties.recordsPerPage();
    }
}
