package io.github.rosinarasto.sync.core.execution.registry;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.util.RegistryMaps;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Registry for {@link SyncTask} implementations.
 */
@Component
public class SyncTaskRegistry {

    private final Map<SyncTaskType, SyncTask> tasks;

    public SyncTaskRegistry(List<SyncTask> taskList) {
        this.tasks = RegistryMaps.toUnmodifiableMap(
                taskList,
                SyncTask::getTaskType,
                task -> "Duplicate SyncTask implementation for task type: " + task.getTaskType()
        );
    }

    public SyncTask getOrThrow(SyncTaskType taskType) {
        SyncTask task = tasks.get(taskType);
        if (task == null) {
            throw new IllegalStateException("No SyncTask registered for " + taskType);
        }
        return task;
    }
}

