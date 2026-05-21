package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.TaskState;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

class SyncTaskStatusServiceTest {

    @Test
    void reactivate_setsActiveStateAndClearsBlockedUntil_forActivitiesTask() {
        SyncTaskStatusService service = new SyncTaskStatusService(
                mock(ActivitiesSyncTaskStatusRepository.class),
                mock(WeightSyncTaskStatusRepository.class)
        );
        ActivitiesSyncTaskStatusEntity task = new ActivitiesSyncTaskStatusEntity(7L);
        task.setTaskState(TaskState.PERMANENTLY_FAILED);
        task.setBlockedUntil(Instant.parse("2026-02-23T10:00:00Z"));

        service.reactivate(task);

        assertEquals(TaskState.ACTIVE, task.getTaskState());
        assertNull(task.getBlockedUntil());
    }

    @Test
    void reactivate_setsActiveStateAndClearsBlockedUntil_forWeightTask() {
        SyncTaskStatusService service = new SyncTaskStatusService(
                mock(ActivitiesSyncTaskStatusRepository.class),
                mock(WeightSyncTaskStatusRepository.class)
        );
        WeightSyncTaskStatusEntity task = new WeightSyncTaskStatusEntity(7L);
        task.setTaskState(TaskState.PERMANENTLY_FAILED);
        task.setBlockedUntil(Instant.parse("2026-02-23T10:00:00Z"));

        service.reactivate(task);

        assertEquals(TaskState.ACTIVE, task.getTaskState());
        assertNull(task.getBlockedUntil());
    }
}
