package io.github.rosinarasto.sync.adapter.strava.client.impl;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.impl.request.StravaRequestFactory;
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
 * Default implementation of {@link StravaApiClient}.
 */
public class StravaApiClientImpl implements StravaApiClient {

    private static final String STRAVA_ACTIVITIES_URL = "https://www.strava.com/api/v3/activities";
    private static final String STRAVA_ATHLETE_URL = "https://www.strava.com/api/v3/athlete";
    private static final int ACTIVITIES_PER_PAGE = 200;

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    private final Clock clock;

    private final RateLimitParser rateLimitParser;
    private final RateLimitService rateLimitService;

    private final StravaTokenValidator stravaTokenValidator;
    private final StravaRequestFactory requestFactory;
    private final StravaRequestValidator stravaRequestValidator;

    public StravaApiClientImpl(
            HttpService httpService,
            JsonMapper jsonMapper,
            Clock clock,
            RateLimitParser rateLimitParser,
            RateLimitService rateLimitService,
            StravaRequestFactory requestFactory,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.rateLimitParser = rateLimitParser;
        this.rateLimitService = rateLimitService;
        this.stravaTokenValidator = stravaTokenValidator;
        this.requestFactory = requestFactory;
        this.stravaRequestValidator = stravaRequestValidator;
    }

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

    public StravaActivityResponse fetchActivity(String accessToken, Long id) {
        stravaTokenValidator.validateAccessToken(accessToken);
        stravaRequestValidator.validateActivityId(id);
        HttpRequest activityRequest = requestFactory.authorizedGet(accessToken, URI.create(STRAVA_ACTIVITIES_URL + "/" + id));

        return sendAndParseJson(activityRequest, StravaActivityResponse.class);
    }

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

    private URI getStravaActivityRequestUri(
            int pageNumber,
            Duration lookBackWindow,
            Instant fetchedUntil,
            boolean isUpdate
    ) {
        Instant now = clock.instant();

        long after = resolveAfter(now, lookBackWindow, fetchedUntil, isUpdate);
        long before = now.getEpochSecond();

        return requestFactory.buildUri(
                STRAVA_ACTIVITIES_URL,
                Map.of(
                        "per_page", String.valueOf(ACTIVITIES_PER_PAGE),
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

    private long resolveWindowAfter(Instant now, Duration lookBackWindow) {
        return now.minus(lookBackWindow).getEpochSecond();
    }
}
