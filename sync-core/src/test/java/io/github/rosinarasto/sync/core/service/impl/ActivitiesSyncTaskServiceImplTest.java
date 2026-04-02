package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncTaskServiceImplTest {

    @Mock
    private ActivitiesSyncTaskStatusRepository repository;

    private ActivitiesSyncTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ActivitiesSyncTaskServiceImpl(repository);
    }

    @Test
    void setManualBoostForAthlete_reactivatesBlockedTask() {
        var task = new ActivitiesSyncTaskStatusEntity(7L);
        task.setTaskState(TaskState.PERMANENTLY_FAILED);
        task.setBlockedUntil(Instant.parse("2026-02-23T10:00:00Z"));

        when(repository.findById(new SyncTaskStatusId(7L, SyncTaskType.ACTIVITIES))).thenReturn(Optional.of(task));

        service.setManualBoostForAthlete(7L, Duration.ofDays(3), true);

        assertEquals(TaskState.ACTIVE, task.getTaskState());
        assertNull(task.getBlockedUntil());
        assertEquals(1, task.getManualBoost());
        assertEquals(Duration.ofDays(3), task.getOverrideLookBackWindow());
        assertEquals(Boolean.TRUE, task.getOverrideIsUpdate());
        verify(repository).save(task);
    }
}
