package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeightSyncTaskServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-04-18T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private WeightSyncTaskStatusRepository repository;

    @Mock
    private SyncTaskStatusService syncTaskStatusService;

    @Captor
    private ArgumentCaptor<WeightSyncTaskStatusEntity> statusCaptor;

    private WeightSyncTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WeightSyncTaskServiceImpl(CLOCK, repository, syncTaskStatusService);
    }

    @Test
    void initWeightSyncTask_setsDeterministicInitialAttemptJitterWithin24Hours() {
        service.initWeightSyncTask(7L);

        verify(repository).save(statusCaptor.capture());
        WeightSyncTaskStatusEntity saved = statusCaptor.getValue();

        assertEquals(7L, saved.getAthleteId());
        assertTrue(!saved.getLastAttemptAt().isAfter(NOW));
        assertTrue(saved.getLastAttemptAt().isAfter(NOW.minus(Duration.ofHours(24)).minusSeconds(1)));
    }

    @Test
    void setManualBoostForAthlete_delegatesReactivation() {
        var task = new WeightSyncTaskStatusEntity(7L);
        task.setTaskState(TaskState.PERMANENTLY_FAILED);
        task.setBlockedUntil(Instant.parse("2026-02-23T10:00:00Z"));

        when(repository.findById(new SyncTaskStatusId(7L, SyncTaskType.WEIGHT))).thenReturn(Optional.of(task));
        doAnswer(invocation -> {
            task.setTaskState(TaskState.ACTIVE);
            task.setBlockedUntil(null);
            return null;
        }).when(syncTaskStatusService).reactivate(task);

        service.setManualBoostForAthlete(7L);

        assertEquals(TaskState.ACTIVE, task.getTaskState());
        assertNull(task.getBlockedUntil());
        assertEquals(1, task.getPriorityBoost());
        verify(syncTaskStatusService).reactivate(task);
        verify(repository).save(task);
    }
}
