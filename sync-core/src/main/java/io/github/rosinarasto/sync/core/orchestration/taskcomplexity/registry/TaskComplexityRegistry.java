package io.github.rosinarasto.sync.core.orchestration.taskcomplexity.registry;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.TaskComplexity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Registry for {@link TaskComplexity} implementations.
 */
@Component
public class TaskComplexityRegistry {

    private final Map<SyncTaskType, TaskComplexity> tasks;

    public TaskComplexityRegistry(List<TaskComplexity> taskList) {
        this.tasks = taskList.stream()
                .collect(Collectors.toUnmodifiableMap(
                        TaskComplexity::getTaskType,
                        Function.identity(),
                        (a, b) -> {
                            throw new IllegalStateException(
                                    "Duplicate TaskComplexity implementation for task type: " + a.getTaskType()
                            );
                        }
                ));
    }

    public Optional<TaskComplexity> find(SyncTaskType taskType) {
        return Optional.ofNullable(tasks.get(taskType));
    }
}

