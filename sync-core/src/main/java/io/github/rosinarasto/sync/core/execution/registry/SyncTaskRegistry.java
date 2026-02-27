package io.github.rosinarasto.sync.core.execution.registry;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Registry for {@link SyncTask} implementations.
 */
@Component
public class SyncTaskRegistry {

    private final Map<SyncTaskType, SyncTask> tasks;

    public SyncTaskRegistry(List<SyncTask> taskList) {
        this.tasks = taskList.stream()
                .collect(Collectors.toUnmodifiableMap(
                        SyncTask::getTaskType,
                        Function.identity(),
                        (a, b) -> {
                            throw new IllegalStateException(
                                    "Duplicate SyncTask implementation for task type: " + a.getTaskType()
                            );
                        }
                ));
    }

    public SyncTask getOrThrow(SyncTaskType taskType) {
        SyncTask task = tasks.get(taskType);
        if (task == null) {
            throw new IllegalStateException("No SyncTask registered for " + taskType);
        }
        return task;
    }
}

