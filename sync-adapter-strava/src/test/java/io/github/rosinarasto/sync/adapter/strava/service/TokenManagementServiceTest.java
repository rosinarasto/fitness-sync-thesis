package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class TokenManagementServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2024-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Mock
    private StravaTokenRepository repository;

    @Mock
    private StravaTokenRefreshService refreshService;

    private TokenManagementService tokenManagementService;

    @BeforeEach
    void setUp() {
        tokenManagementService = new TokenManagementService(repository, refreshService, CLOCK);
    }

    @Test
    void ensureValidToken_doesNothingWhenTokenNotExpired() {
        var token = new StravaTokenEntity(
                1L,
                "access",
                "refresh",
                Instant.parse("2024-01-02T00:00:00Z")
        );

        tokenManagementService.ensureValidToken(token);

        verify(refreshService, never()).refreshAccessToken(token);
        verify(repository, never()).save(token);
    }

    @Test
    void ensureValidToken_refreshesAndPersistsWhenExpiredAndRefreshPopulatesFields() {
        var token = new StravaTokenEntity(
                1L,
                "old-access",
                "old-refresh",
                Instant.parse("2023-12-31T00:00:00Z")
        );

        doAnswer(inv -> {
            token.setAccessToken("new-access");
            token.setRefreshToken("new-refresh");
            token.setAccessExpiration(Instant.parse("2024-01-03T00:00:00Z"));
            return null;
        }).when(refreshService).refreshAccessToken(token);

        tokenManagementService.ensureValidToken(token);

        verify(refreshService).refreshAccessToken(token);
        verify(repository).save(token);
    }

    @Test
    void ensureValidToken_throwsWhenRefreshLeavesMissingFields() {
        var token = new StravaTokenEntity(
                1L,
                "old-access",
                "old-refresh",
                Instant.parse("2023-12-31T00:00:00Z")
        );

        // Simulate a broken refresh that leaves required fields missing.
        doAnswer(inv -> {
            token.setAccessToken(null);
            token.setRefreshToken(null);
            token.setAccessExpiration(null);
            return null;
        }).when(refreshService).refreshAccessToken(token);

        assertThrows(TransientApiException.class, () -> tokenManagementService.ensureValidToken(token));

        verify(refreshService).refreshAccessToken(token);
        verify(repository, never()).save(token);
    }
}
