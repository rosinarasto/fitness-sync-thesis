package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.client.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAthleteWeightResponse;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import io.github.rosinarasto.sync.core.api.RateLimitService;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * HTTP client for strava api endpoints.
 */
public class StravaApiClient {

    private static final String STRAVA_ACTIVITIES_URL = "https://www.strava.com/api/v3/activities";
    private static final String STRAVA_ATHLETE_URL = "https://www.strava.com/api/v3/athlete";

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    private final Clock clock;

    private final RateLimitParser rateLimitParser;
    private final RateLimitService rateLimitService;

    private final StravaPagingProperties pagingProperties;
    private final StravaTokenValidator stravaTokenValidator;
    private final StravaRequestFactory requestFactory;
    private final StravaRequestValidator stravaRequestValidator;

    public StravaApiClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            Clock clock,
            RateLimitParser rateLimitParser,
            RateLimitService rateLimitService,
            StravaPagingProperties pagingProperties,
            StravaRequestFactory requestFactory,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.rateLimitParser = rateLimitParser;
        this.rateLimitService = rateLimitService;
        this.pagingProperties = pagingProperties;
        this.stravaTokenValidator = stravaTokenValidator;
        this.requestFactory = requestFactory;
        this.stravaRequestValidator = stravaRequestValidator;
    }

    /**
     * Fetches a page of activity IDs for the authenticated athlete.
     *
     * @param accessToken Strava OAuth access token
     * @param pageNumber  page number to request (1-based)
     * @param lookBackWindow overlap window used when querying activities
     * @param fetchedUntil last fetched timestamp used as a refresh cursor (ignored for update runs)
     * @param isUpdate     update run scans the whole time window, refresh run uses cursor within the time window
     * @return array of activity stubs (containing at least the activity ID)
     */
    public StravaActivitiesResponse[] getActivitiesForAthlete(
            String accessToken,
            int pageNumber,
            Duration lookBackWindow,
            Instant fetchedUntil,
            boolean isUpdate
    ) {
        stravaTokenValidator.validateAccessToken(accessToken);
        stravaRequestValidator.validatePageNumber(pageNumber);
        stravaRequestValidator.validateLookBackWindow(lookBackWindow);
        HttpRequest activitiesRequest = requestFactory.authorizedGet(
                accessToken,
                getStravaActivityRequestUri(pageNumber, lookBackWindow, fetchedUntil, isUpdate)
        );

        return sendAndParseJson(activitiesRequest, StravaActivitiesResponse[].class);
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
        HttpRequest activityRequest = requestFactory.authorizedGet(accessToken, URI.create(STRAVA_ACTIVITIES_URL + "/" + id));

        return sendAndParseJson(activityRequest, StravaActivityResponse.class);
    }

    /**
     * Fetches current athlete profile information used by this application (currently weight).
     *
     * @param accessToken Strava OAuth access token
     * @return athlete response returned by Strava
     */
    public StravaAthleteWeightResponse fetchAthleteWeight(String accessToken) {
        stravaTokenValidator.validateAccessToken(accessToken);
        HttpRequest athleteWeightRequest = requestFactory.authorizedGet(accessToken, URI.create(STRAVA_ATHLETE_URL));

        return sendAndParseJson(athleteWeightRequest, StravaAthleteWeightResponse.class);

    }

    private <T> T sendAndParseJson(HttpRequest request, Class<T> clazz) {
        HttpResponse<String> response = httpService.sendRequestAndReturnRawResponse(request);
        rateLimitParser.parse(response.headers()).ifPresent(rateLimitService::update);
        httpService.resolveStatus(response);
        return jsonMapper.mapJsonToObject(response.body(), clazz);
    }

    private URI getStravaActivityRequestUri(int pageNumber, Duration lookBackWindow, Instant fetchedUntil, boolean isUpdate) {
        Instant now = clock.instant();

        long after = resolveAfter(now, lookBackWindow, fetchedUntil, isUpdate);
        long before = resolveBefore(now, lookBackWindow, fetchedUntil, isUpdate);

        return requestFactory.buildUri(
                STRAVA_ACTIVITIES_URL,
                Map.of(
                        "per_page", String.valueOf(pagingProperties.recordsPerPage()),
                        "page", String.valueOf(pageNumber),
                        "after", String.valueOf(after),
                        "before", String.valueOf(before)
                )
        );
    }

    private long resolveAfter(Instant now, Duration lookBackWindow, Instant fetchedUntil, boolean isUpdate) {
        if (isUpdate || fetchedUntil == null) {
            return resolveWindowAfter(now, lookBackWindow);
        }

        long after = fetchedUntil.minus(lookBackWindow).getEpochSecond();
        return Math.min(after, now.getEpochSecond());
    }

    private long resolveBefore(Instant now, Duration lookBackWindow, Instant fetchedUntil, boolean isUpdate) {
        if (isUpdate || fetchedUntil == null) {
            return now.getEpochSecond();
        }

        long before = fetchedUntil.plus(lookBackWindow).getEpochSecond();
        return Math.min(before, now.getEpochSecond());
    }

    private long resolveWindowAfter(Instant now, Duration lookBackWindow) {
        return now.minus(lookBackWindow).getEpochSecond();
    }
}
