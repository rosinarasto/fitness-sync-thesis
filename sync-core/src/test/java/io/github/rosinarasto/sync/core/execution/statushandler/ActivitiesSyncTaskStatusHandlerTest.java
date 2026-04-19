package io.github.rosinarasto.sync.core.execution.statushandler;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

class ActivitiesSyncTaskStatusHandlerTest {

    @Test
    void onSuccess_restoresBlockedUntilFromDiscoveryHint_andClearsTransientHint() {
        ActivitiesSyncTaskStatusRepository repository = mock(ActivitiesSyncTaskStatusRepository.class);
        ActivitiesSyncTaskStatusHandler handler = new ActivitiesSyncTaskStatusHandler(repository);
        ActivitiesSyncTaskStatusEntity status = new ActivitiesSyncTaskStatusEntity(1L);
        Instant blockedUntil = Instant.parse("2026-04-06T16:00:00Z");

        status.setOverrideIsUpdate(true);
        status.setOverrideLookBackWindow(java.time.Duration.ofDays(7));
        status.setNextBlockedUntilHint(blockedUntil);
        status.setNextPriorityBoostHint(2);

        handler.onSuccess(status);

        assertEquals(blockedUntil, status.getBlockedUntil());
        assertEquals(2, status.getPriorityBoost());
        assertNull(status.getNextBlockedUntilHint());
        assertNull(status.getNextPriorityBoostHint());
        assertEquals(Boolean.TRUE, status.getOverrideIsUpdate());
        assertEquals(java.time.Duration.ofDays(7), status.getOverrideLookBackWindow());
    }
}
