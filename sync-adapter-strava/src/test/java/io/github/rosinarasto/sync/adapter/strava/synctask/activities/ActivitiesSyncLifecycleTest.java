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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
    void completeCursor_updatesFetchedUntilAndMarksSyncFlowCompleted() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setOverrideIsUpdate(true);
        status.setOverrideLookBackWindow(Duration.ofDays(7));
        status.setPriorityBoost(6);
        var cursor = cursor();
        cursor.setMaxStartDate(Instant.parse("2024-01-02T10:00:00Z"));

        lifecycle.completeCursor(status, cursor, ATHLETE_ID);

        assertEquals(cursor.getMaxStartDate(), status.getFetchedUntil());
        assertEquals(6, status.getPriorityBoost());
        assertEquals(Boolean.TRUE, status.getOverrideIsUpdate());
        assertEquals(Duration.ofDays(7), status.getOverrideLookBackWindow());
        assertTrue(status.isSyncFlowCompleted());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void completeEmptyDiscovery_usesDiscoveryBackoffAndMarksSyncFlowCompleted() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setConsecutiveEmptyDiscoveries(1);
        status.setOverrideIsUpdate(true);
        status.setOverrideLookBackWindow(Duration.ofDays(7));
        status.setPriorityBoost(6);
        var cursor = cursor();
        cursor.setMaxStartDate(Instant.parse("2024-01-05T10:00:00Z"));
        Instant discoveredAt = Instant.parse("2026-04-06T10:00:00Z");

        lifecycle.completeEmptyDiscovery(status, cursor, discoveredAt);

        assertEquals(2, status.getConsecutiveEmptyDiscoveries());
        assertEquals(cursor.getMaxStartDate(), status.getFetchedUntil());
        assertEquals(discoveredAt.plus(Duration.ofHours(24)), status.getNextBlockedUntilHint());
        assertEquals(6, status.getPriorityBoost());
        assertEquals(Boolean.TRUE, status.getOverrideIsUpdate());
        assertEquals(Duration.ofDays(7), status.getOverrideLookBackWindow());
        assertTrue(status.isSyncFlowCompleted());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void addPendingPriorityBoost_addsPendingCountToExistingPriorityBoost() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setPriorityBoost(1);

        lifecycle.addPendingPriorityBoost(status, 2);
        assertEquals(3, status.getPriorityBoost());
    }

    @Test
    void consumeFetchedDetailPriorityBoost_decrementsPriorityBoost() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setPriorityBoost(5);

        lifecycle.consumeFetchedDetailPriorityBoost(status);
        assertEquals(4, status.getPriorityBoost());
    }

    @Test
    void consumeFetchedDetailPriorityBoost_doesNotGoBelowZero() {
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);

        lifecycle.consumeFetchedDetailPriorityBoost(status);
        assertEquals(0, status.getPriorityBoost());
    }

    private StravaActivitiesCursorEntity cursor() {
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        return cursor;
    }
}
