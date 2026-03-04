package io.github.rosinarasto.sync.core.orchestration.taskcomplexity.registry;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.TaskComplexity;
import io.github.rosinarasto.sync.core.util.RegistryMaps;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registry for {@link TaskComplexity} implementations.
 */
@Component
public class TaskComplexityRegistry {

    private final Map<SyncTaskType, TaskComplexity> tasks;

    public TaskComplexityRegistry(List<TaskComplexity> taskList) {
        this.tasks = RegistryMaps.toUnmodifiableMap(
                taskList,
                TaskComplexity::getTaskType,
                task -> "Duplicate TaskComplexity implementation for task type: " + task.getTaskType()
        );
    }

    public Optional<TaskComplexity> find(SyncTaskType taskType) {
        return Optional.ofNullable(tasks.get(taskType));
    }
}

