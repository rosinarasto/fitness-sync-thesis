package io.github.rosinarasto.sync.core.orchestration.taskcomplexity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.registry.TaskComplexityRegistry;
import java.util.Optional;

/**
 * Facade for calculating task complexity.
 */
public class TaskComplexityCalculator {

    private final TaskComplexityRegistry registry;

    public TaskComplexityCalculator(TaskComplexityRegistry registry) {
        this.registry = registry;
    }

    public Optional<Integer> calculateComplexity(SyncTaskType taskType, Long athleteId) {
        return registry.find(taskType)
                .map(taskComplexity -> taskComplexity.calculate(athleteId));
    }
}
