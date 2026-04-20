package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncLifecycleTest {

    private static final Long ATHLETE_ID = 123L;

    @Mock
    private ActivitiesSyncTaskStatusHandler statusHandler;

    @Mock
    private StravaActivitiesCursorService cursorService;

    private ActivitiesSyncLifecycle lifecycle;

    @BeforeEach
    void setUp() {
        lifecycle = new ActivitiesSyncLifecycle(statusHandler, cursorService);
    }

    @Test
    void completeCursor_updatesFetchedUntilAndClearsManualState() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setOverrideIsUpdate(true);
        status.setOverrideLookBackWindow(Duration.ofDays(7));
        status.setNextPriorityBoostHint(5);
        var cursor = cursor();
        cursor.setMaxStartDate(Instant.parse("2024-01-02T10:00:00Z"));

        lifecycle.completeCursor(status, cursor, ATHLETE_ID);

        assertEquals(cursor.getMaxStartDate(), status.getFetchedUntil());
        assertNull(status.getNextPriorityBoostHint());
        assertNull(status.getOverrideIsUpdate());
        assertNull(status.getOverrideLookBackWindow());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void completeEmptyDiscovery_usesDiscoveryBackoffAndClearsManualState() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setConsecutiveEmptyDiscoveries(1);
        status.setOverrideIsUpdate(true);
        status.setOverrideLookBackWindow(Duration.ofDays(7));
        status.setNextPriorityBoostHint(5);
        var cursor = cursor();
        cursor.setMaxStartDate(Instant.parse("2024-01-05T10:00:00Z"));
        Instant discoveredAt = Instant.parse("2026-04-06T10:00:00Z");

        lifecycle.completeEmptyDiscovery(status, cursor, discoveredAt);

        assertEquals(2, status.getConsecutiveEmptyDiscoveries());
        assertEquals(cursor.getMaxStartDate(), status.getFetchedUntil());
        assertEquals(discoveredAt.plus(Duration.ofHours(24)), status.getNextBlockedUntilHint());
        assertNull(status.getNextPriorityBoostHint());
        assertNull(status.getOverrideIsUpdate());
        assertNull(status.getOverrideLookBackWindow());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void persistOngoingProgress_setsPriorityBoostHintForPendingDetails() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setPriorityBoost(1);
        var cursor = cursor();
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of(10L, 11L));
        cursor.setPendingIndex(0);

        lifecycle.persistOngoingProgress(status, cursor);

        assertEquals(3, status.getNextPriorityBoostHint());
        verify(cursorService).save(cursor);
    }

    @Test
    void persistOngoingProgress_addsAllRemainingPendingDetailsToPriorityBoostHint() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setPriorityBoost(1);
        var cursor = cursor();
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of(10L, 11L, 12L, 13L, 14L));
        cursor.setPendingIndex(0);

        lifecycle.persistOngoingProgress(status, cursor);

        assertEquals(6, status.getNextPriorityBoostHint());
        verify(cursorService).save(cursor);
    }

    @Test
    void persistOngoingProgress_clearsPriorityBoostHintWhenNothingRemains() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setNextPriorityBoostHint(5);
        var cursor = cursor();
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of(10L));
        cursor.setPendingIndex(1);

        lifecycle.persistOngoingProgress(status, cursor);

        assertNull(status.getNextPriorityBoostHint());
        verify(cursorService).save(cursor);
    }

    private StravaActivitiesCursorEntity cursor() {
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        return cursor;
    }
}
