package io.github.rosinarasto.sync.adapter.strava.client;

import io.github.rosinarasto.sync.adapter.strava.client.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.orchestration.ratelimit.RateLimitServiceImpl;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StravaApiClientActivityUriTest {

    @Test
    void getActivitiesForAthlete_refresh_usesCursorWindowWithOverlapAndBoundedBefore() {
        var httpService = mock(HttpService.class);
        var jsonMapper = mock(JsonMapper.class);

        var requestFactory = new StravaRequestFactory();
        var clock = Clock.fixed(Instant.parse("2024-01-10T10:00:00Z"), ZoneOffset.UTC);
        var paging = new StravaPagingProperties(10, 200);
        var parser = new RateLimitParser(clock);
        var service = new RateLimitServiceImpl(clock);

        var client = new StravaApiClient(
                httpService,
                jsonMapper,
                clock,
                parser,
                service,
                paging,
                requestFactory,
                new StravaTokenValidator(),
                new StravaRequestValidator()
        );

        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("[]");
        when(response.headers()).thenReturn(HttpHeaders.of(Map.of(), (k, v) -> true));

        when(httpService.sendRequestAndReturnRawResponse(any(HttpRequest.class))).thenReturn(response);
        when(jsonMapper.mapJsonToObject(eq("[]"), eq(StravaActivitiesResponse[].class)))
                .thenReturn(new StravaActivitiesResponse[0]);

        var fetchedUntil = Instant.parse("2024-01-10T09:00:00Z");

        client.getActivitiesForAthlete("access", 1, 2, fetchedUntil, false);

        var requestCaptor = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpService).sendRequestAndReturnRawResponse(requestCaptor.capture());

        URI uri = requestCaptor.getValue().uri();
        assertEquals(
                "https://www.strava.com/api/v3/activities?after=1704876900&before=1704880800&page=1&per_page=200",
                uri.toString()
        );
    }

    @Test
    void getActivitiesForAthlete_update_usesNowWindow() {
        var httpService = mock(HttpService.class);
        var jsonMapper = mock(JsonMapper.class);

        var requestFactory = new StravaRequestFactory();
        var clock = Clock.fixed(Instant.parse("2024-01-10T10:00:00Z"), ZoneOffset.UTC);
        var paging = new StravaPagingProperties(10, 200);
        var parser = new RateLimitParser(clock);
        var service = new RateLimitServiceImpl(clock);

        var client = new StravaApiClient(
                httpService,
                jsonMapper,
                clock,
                parser,
                service,
                paging,
                requestFactory,
                new StravaTokenValidator(),
                new StravaRequestValidator()
        );

        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("[]");
        when(response.headers()).thenReturn(HttpHeaders.of(Map.of(), (k, v) -> true));

        when(httpService.sendRequestAndReturnRawResponse(any(HttpRequest.class))).thenReturn(response);
        when(jsonMapper.mapJsonToObject(eq("[]"), eq(StravaActivitiesResponse[].class)))
                .thenReturn(new StravaActivitiesResponse[0]);

        client.getActivitiesForAthlete("access", 2, 2, Instant.EPOCH, true);

        var requestCaptor = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpService).sendRequestAndReturnRawResponse(requestCaptor.capture());

        URI uri = requestCaptor.getValue().uri();
        assertEquals(
                "https://www.strava.com/api/v3/activities?after=1704708000&before=1704880800&page=2&per_page=200",
                uri.toString()
        );
    }
}
