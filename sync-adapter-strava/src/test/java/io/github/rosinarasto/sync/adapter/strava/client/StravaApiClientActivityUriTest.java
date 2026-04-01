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
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.orchestration.ratelimit.RateLimitServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.net.ssl.SSLSession;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StravaApiClientActivityUriTest {

    private static final Instant NOW = Instant.parse("2024-01-10T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final StravaPagingProperties PAGING = new StravaPagingProperties(10, 200);

    private static final HttpHeaders NO_HEADERS = HttpHeaders.of(Map.of(), (k, v) -> true);
    private static final HttpResponse<String> OK_EMPTY_ARRAY = new TestHttpResponse(200, "[]", NO_HEADERS);

    @Mock
    HttpService httpService;

    @Mock
    JsonMapper jsonMapper;

    private StravaApiClient client;

    @BeforeEach
    void setUp() {
        var requestFactory = new StravaRequestFactory();
        var parser = new RateLimitParser(CLOCK);
        RateLimitService rateLimitService = new RateLimitServiceImpl(CLOCK, new RateLimitSettings(0));

        client = new StravaApiClient(
                httpService,
                jsonMapper,
                CLOCK,
                parser,
                rateLimitService,
                PAGING,
                requestFactory,
                new StravaTokenValidator(),
                new StravaRequestValidator()
        );

        when(httpService.sendRequestAndReturnRawResponse(any(HttpRequest.class))).thenReturn(OK_EMPTY_ARRAY);
        when(jsonMapper.mapJsonToObject(eq("[]"), eq(StravaActivitiesResponse[].class)))
                .thenReturn(new StravaActivitiesResponse[0]);
    }

    @Test
    void getActivitiesForAthlete_refresh_usesCursorWindowWithOverlap_andCapsBeforeAtNow() {
        URI uri = requestActivitiesUri(1, Duration.ofMinutes(5), Instant.parse("2024-01-10T09:00:00Z"), false);

        assertEquals(
                "https://www.strava.com/api/v3/activities?after=1704876900&before=1704880800&page=1&per_page=200",
                uri.toString()
        );
    }

    @Test
    void getActivitiesForAthlete_update_usesNowWindow() {
        URI uri = requestActivitiesUri(2, Duration.ofDays(2), Instant.EPOCH, true);

        assertEquals(
                "https://www.strava.com/api/v3/activities?after=1704708000&before=1704880800&page=2&per_page=200",
                uri.toString()
        );
    }

    @Test
    void getActivitiesForAthlete_update_ignoresFetchedUntil() {
        URI uri = requestActivitiesUri(1, Duration.ofDays(2), Instant.parse("2000-01-01T00:00:00Z"), true);

        assertEquals(
                "https://www.strava.com/api/v3/activities?after=1704708000&before=1704880800&page=1&per_page=200",
                uri.toString()
        );
    }

    private URI requestActivitiesUri(int page, Duration lookBackWindow, Instant fetchedUntil, boolean isUpdate) {
        client.getActivitiesForAthlete("access", page, lookBackWindow, fetchedUntil, isUpdate);

        var requestCaptor = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpService).sendRequestAndReturnRawResponse(requestCaptor.capture());
        return requestCaptor.getValue().uri();
    }

    /**
     * Minimal concrete response used to avoid mocking {@link HttpResponse}.
     */
    private record TestHttpResponse(int statusCode, String body, HttpHeaders headers) implements HttpResponse<String> {
        @Override
        public HttpRequest request() {
            return null;
        }

        @Override
        public Optional<HttpResponse<String>> previousResponse() {
            return Optional.empty();
        }

        @Override
        public HttpClient.Version version() {
            return HttpClient.Version.HTTP_1_1;
        }

        @Override
        public Optional<SSLSession> sslSession() {
            return Optional.empty();
        }

        @Override
        public URI uri() {
            return null;
        }
    }
}
