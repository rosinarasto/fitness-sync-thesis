package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeightSyncTaskServiceImplTest {

    @Mock
    private WeightSyncTaskStatusRepository repository;

    private WeightSyncTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WeightSyncTaskServiceImpl(repository);
    }

    @Test
    void setManualBoostForAthlete_reactivatesBlockedTask() {
        var task = new WeightSyncTaskStatusEntity(7L);
        task.setTaskState(TaskState.PERMANENTLY_FAILED);
        task.setBlockedUntil(Instant.parse("2026-02-23T10:00:00Z"));

        when(repository.findById(new SyncTaskStatusId(7L, SyncTaskType.WEIGHT))).thenReturn(Optional.of(task));

        service.setManualBoostForAthlete(7L);

        assertEquals(TaskState.ACTIVE, task.getTaskState());
        assertNull(task.getBlockedUntil());
        assertEquals(1, task.getManualBoost());
        verify(repository).save(task);
    }
}
