package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.exception.HttpException;
import io.github.rosinarasto.sync.adapter.strava.exception.StravaApiException;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.model.StravaAthleteResponse;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * HTTP client for strava api endpoints.
 */
@Component
public class StravaApiClient {

    private static final int RECORDS_PER_PAGE = 200;
    private static final String STRAVA_ACTIVITIES_URL = "https://www.strava.com/api/v3/activities";
    private static final String STRAVA_ATHLETE_URL = "https://www.strava.com/api/v3/athlete";

    private final HttpService httpService;

    private final JsonMapper jsonMapper;

    public StravaApiClient(
            HttpService httpService,
            JsonMapper jsonMapper
    ) {
        this.httpService = httpService;
        this.jsonMapper = jsonMapper;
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
        HttpRequest activitiesRequest = HttpRequest
                .newBuilder(getStravaActivityRequestUri(accessToken, pageNumber, days))
                .build();

        try {
            var response = jsonMapper.mapJsonToObject(
                    httpService.sendRequestAndParseRawResponse(activitiesRequest), StravaActivitiesResponse[].class);

            return response.orElseThrow(() -> new StravaApiException("Failed to fetch athlete's activities."));
        } catch (HttpException e) {
            throw new StravaApiException("Failed to fetch athlete's activities: " + e.getMessage(), e.getCause());
        }
    }

    /**
     * Fetches full activity detail for a specific activity ID.
     *
     * @param accessToken Strava OAuth access token
     * @param id          Strava activity ID
     * @return activity details returned by Strava
     */
    public StravaActivityResponse fetchActivity(String accessToken, String id) {
        HttpRequest activitiesRequest = HttpRequest
                .newBuilder(URI.create(STRAVA_ACTIVITIES_URL + "/" + id + "?access_token=" + accessToken))
                .build();

        try {
            var response = jsonMapper.mapJsonToObject(
                    httpService.sendRequestAndParseRawResponse(activitiesRequest), StravaActivityResponse.class
            );

            return response.orElseThrow(() -> new StravaApiException("Failed to fetch activity."));
        } catch (HttpException e) {
            throw new StravaApiException("Failed to fetch activity: " + e.getMessage(), e.getCause());
        }
    }

    /**
     * Fetches current athlete profile information used by this application (currently weight).
     *
     * @param accessToken Strava OAuth access token
     * @return athlete response returned by Strava
     */
    public StravaAthleteResponse fetchAthleteWeight(String accessToken) {
        HttpRequest athleteRequest = HttpRequest
                .newBuilder(URI.create(STRAVA_ATHLETE_URL + "?access_token=" + accessToken))
                .build();

        try {
            var response = jsonMapper.mapJsonToObject(
                    httpService.sendRequestAndParseRawResponse(athleteRequest), StravaAthleteResponse.class
            );

            return response.orElseThrow(() -> new StravaApiException("Failed to fetch athlete."));
        } catch (HttpException e) {
            throw new StravaApiException("Failed to fetch athlete: " + e.getMessage(), e.getCause());
        }

    }

    private URI getStravaActivityRequestUri(String accessToken, int pageNumber, int days) {
        String requestUrl = STRAVA_ACTIVITIES_URL + "?access_token=" + accessToken
                + "&per_page=%d"
                + "&page=%d&after="
                + LocalDateTime.now().minusDays(days).toEpochSecond(ZoneOffset.UTC)
                + "&before="
                + LocalDateTime.now().toEpochSecond(ZoneOffset.UTC);

        return URI.create(String.format(requestUrl, RECORDS_PER_PAGE, pageNumber));
    }
}
