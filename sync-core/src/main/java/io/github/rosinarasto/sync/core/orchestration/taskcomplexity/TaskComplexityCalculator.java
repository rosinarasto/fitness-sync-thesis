package io.github.rosinarasto.sync.core.orchestration.taskcomplexity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.registry.TaskComplexityRegistry;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Facade for calculating task complexity.
 */
@Component
public class TaskComplexityCalculator {

    private final TaskComplexityRegistry registry;

    public TaskComplexityCalculator(TaskComplexityRegistry registry) {
        this.registry = registry;
    }

    public Optional<Integer> calculateComplexity(SyncTaskType taskType, String subjectId) {
        return registry.find(taskType)
                .map(taskComplexity -> taskComplexity.calculate(subjectId));
    }
}
