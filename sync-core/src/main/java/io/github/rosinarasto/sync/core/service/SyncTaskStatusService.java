package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import java.util.ArrayList;
import java.util.List;

/**
 * Service providing access to sync task statuses across all task types.
 */
public class SyncTaskStatusService {

    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;
    private final WeightSyncTaskStatusRepository weightSyncTaskStatusRepository;

    public SyncTaskStatusService(
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository,
            WeightSyncTaskStatusRepository weightSyncTaskStatusRepository
    ) {
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
        this.weightSyncTaskStatusRepository = weightSyncTaskStatusRepository;
    }

    public List<SyncTaskStatusBaseEntity> getAllNonBlockedTasks() {
        var all = new ArrayList<SyncTaskStatusBaseEntity>();
        all.addAll(activitiesSyncTaskStatusRepository.findAllNonBlocked());
        all.addAll(weightSyncTaskStatusRepository.findAllNonBlocked());
        return all;
    }
}
