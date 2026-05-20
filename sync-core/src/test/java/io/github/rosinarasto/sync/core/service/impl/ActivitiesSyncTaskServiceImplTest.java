package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncTaskServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-04-18T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private ActivitiesSyncTaskStatusRepository repository;

    @Mock
    private SyncTaskStatusService syncTaskStatusService;

    @Captor
    private ArgumentCaptor<ActivitiesSyncTaskStatusEntity> statusCaptor;

    private ActivitiesSyncTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ActivitiesSyncTaskServiceImpl(CLOCK, repository, syncTaskStatusService);
    }

    @Test
    void initActivitiesSyncTask_setsDeterministicInitialAttemptJitterWithin24Hours() {
        service.initActivitiesSyncTask(7L);

        verify(repository).save(statusCaptor.capture());
        ActivitiesSyncTaskStatusEntity saved = statusCaptor.getValue();

        assertEquals(7L, saved.getAthleteId());
        assertTrue(!saved.getLastAttemptAt().isAfter(NOW));
        assertTrue(saved.getLastAttemptAt().isAfter(NOW.minus(Duration.ofHours(24)).minusSeconds(1)));
    }

    @Test
    void setManualBoostForAthlete_delegatesReactivationAndResetsBoostAndDiscoveryBackoff() {
        var task = new ActivitiesSyncTaskStatusEntity(7L);
        task.setTaskState(TaskState.PERMANENTLY_FAILED);
        task.setBlockedUntil(Instant.parse("2026-02-23T10:00:00Z"));
        task.setConsecutiveEmptyDiscoveries(2);
        task.setNextBlockedUntilHint(Instant.parse("2026-02-24T10:00:00Z"));
        task.setPriorityBoost(4);

        when(repository.findById(new SyncTaskStatusId(7L, SyncTaskType.ACTIVITIES))).thenReturn(Optional.of(task));
        doAnswer(invocation -> {
            task.setTaskState(TaskState.ACTIVE);
            task.setBlockedUntil(null);
            return null;
        }).when(syncTaskStatusService).reactivate(task);

        service.setManualBoostForAthlete(7L, Duration.ofDays(3), true);

        assertEquals(TaskState.ACTIVE, task.getTaskState());
        assertNull(task.getBlockedUntil());
        assertEquals(1, task.getPriorityBoost());
        assertEquals(Duration.ofDays(3), task.getOverrideLookBackWindow());
        assertEquals(Boolean.TRUE, task.getOverrideIsUpdate());
        assertEquals(0, task.getConsecutiveEmptyDiscoveries());
        assertNull(task.getNextBlockedUntilHint());
        verify(syncTaskStatusService).reactivate(task);
        verify(repository).save(task);
    }

    @Test
    void setManualBoost_resetsExistingPriorityBoostForAllActivitiesTasks() {
        var first = new ActivitiesSyncTaskStatusEntity(7L);
        first.setPriorityBoost(6);
        var second = new ActivitiesSyncTaskStatusEntity(8L);
        second.setPriorityBoost(2);

        when(repository.findAll()).thenReturn(List.of(first, second));

        service.setManualBoost(Duration.ofDays(5), false);

        assertEquals(1, first.getPriorityBoost());
        assertEquals(1, second.getPriorityBoost());
        assertEquals(Duration.ofDays(5), first.getOverrideLookBackWindow());
        assertEquals(Duration.ofDays(5), second.getOverrideLookBackWindow());
        assertEquals(Boolean.FALSE, first.getOverrideIsUpdate());
        assertEquals(Boolean.FALSE, second.getOverrideIsUpdate());
        verify(repository).saveAll(List.of(first, second));
    }
}
