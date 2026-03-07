package io.github.rosinarasto.sync.core.execution.registry;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.util.RegistryMaps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;
import java.util.Map;

/**
 * Registry for {@link SyncTask} implementations.
 */
public class SyncTaskRegistry {

    private static final Logger log = LoggerFactory.getLogger(SyncTaskRegistry.class);

    private final Map<SyncTaskType, SyncTask> tasks;

    public SyncTaskRegistry(List<SyncTask> taskList) {
        log.debug("Initializing SyncTaskRegistry with {} tasks", taskList.size());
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

