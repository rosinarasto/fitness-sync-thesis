package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StravaActivitiesServiceTest {

    @Mock
    StravaApiClient apiClient;

    @Mock
    StravaActivityMapper mapper;

    private final StravaTokenValidator tokenValidator = new StravaTokenValidator();
    private final StravaRequestValidator requestValidator = new StravaRequestValidator();

    @Test
    void getActivityIds_pagesUntilLastPageAndRemovesDuplicatesKeepingStableOrder() {
        var service = new StravaActivitiesService(
                apiClient,
                mapper,
                new StravaPagingProperties(10, 2),
                tokenValidator,
                requestValidator
        );

        var token = new StravaTokenEntity(1L, "access", "refresh", Instant.EPOCH);

        when(apiClient.getActivitiesForAthlete("access", 1, 5, null, false)).thenReturn(
                new StravaActivitiesResponse[]{new StravaActivitiesResponse(1L), new StravaActivitiesResponse(2L)}
        );
        when(apiClient.getActivitiesForAthlete("access", 2, 5, null, false)).thenReturn(
                new StravaActivitiesResponse[]{new StravaActivitiesResponse(2L), new StravaActivitiesResponse(3L)}
        );
        // Short page -> should stop paging
        when(apiClient.getActivitiesForAthlete("access", 3, 5, null, false)).thenReturn(
                new StravaActivitiesResponse[]{new StravaActivitiesResponse(4L)}
        );

        var ids = service.getActivityIds(token, 5, null, false);

        assertEquals(List.of(1L, 2L, 3L, 4L), ids);
        verify(apiClient, times(1)).getActivitiesForAthlete("access", 1, 5, null, false);
        verify(apiClient, times(1)).getActivitiesForAthlete("access", 2, 5, null, false);
        verify(apiClient, times(1)).getActivitiesForAthlete("access", 3, 5, null, false);
        verify(apiClient, never()).getActivitiesForAthlete("access", 4, 5, null, false);
    }

    @Test
    void fetchActivities_returnsEmptyWhenNoIdsProvided() {
        var service = new StravaActivitiesService(
                apiClient,
                mapper,
                new StravaPagingProperties(2, 200),
                tokenValidator,
                requestValidator
        );

        var token = new StravaTokenEntity(1L, "access", "refresh", Instant.EPOCH);

        assertTrue(service.fetchActivities(token, null).isEmpty());
        assertTrue(service.fetchActivities(token, List.of()).isEmpty());

        verify(apiClient, never()).fetchActivity(any(), any());
        verify(mapper, never()).toDto(any());
    }

    @Test
    void fetchActivities_skipsInvalidIds() {
        var service = new StravaActivitiesService(
                apiClient,
                mapper,
                new StravaPagingProperties(2, 200),
                tokenValidator,
                requestValidator
        );

        var token = new StravaTokenEntity(1L, "access", "refresh", Instant.EPOCH);

        var response10 = new StravaActivityResponse(10L, 12.0, "2020-01-01T10:15:30Z", "2020-01-01T10:15:30Z", "Run", 1.0, 2.0, 3.0, 4.0, 5.0);
        when(apiClient.fetchActivity("access", 10L)).thenReturn(response10);
        when(mapper.toDto(response10)).thenReturn(new StravaActivityDto(10L, Instant.EPOCH, null, 12.0, null, null, null, null, null, "Run"));

        // List.of(...) does not allow null elements, but we want to verify null IDs are skipped.
        var result = service.fetchActivities(token, Arrays.asList(null, -1L, 0L, 10L));

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).stravaId());

        // Only valid ID should be fetched
        verify(apiClient).fetchActivity("access", 10L);
        verify(apiClient, never()).fetchActivity(eq("access"), eq(-1L));
        verify(apiClient, never()).fetchActivity(eq("access"), eq(0L));
        verify(mapper).toDto(response10);

        // Ensure we actually passed the same token access token
        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(apiClient).fetchActivity(tokenCaptor.capture(), eq(10L));
        assertEquals("access", tokenCaptor.getValue());
    }
}
