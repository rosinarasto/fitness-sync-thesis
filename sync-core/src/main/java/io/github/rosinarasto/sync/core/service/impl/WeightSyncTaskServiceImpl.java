package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Default {@link WeightSyncTaskService} implementation.
 */
@Service
public class WeightSyncTaskServiceImpl implements WeightSyncTaskService {

    private final WeightSyncTaskStatusRepository weightSyncTaskStatusRepository;

    public WeightSyncTaskServiceImpl(
            WeightSyncTaskStatusRepository weightSyncTaskStatusRepository
    ) {
        this.weightSyncTaskStatusRepository = weightSyncTaskStatusRepository;
    }

    @Override
    public void initWeightSyncTask(String subjectId) {
        weightSyncTaskStatusRepository.save(new WeightSyncTaskStatusEntity(subjectId));
    }

    @Override
    public List<String> setManualBoost() {
        var tasks = weightSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> task.setManualBoost(task.getManualBoost() + 1));

        weightSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getSubjectId()).toList();
    }

    @Override
    public void setManualBoostForSubject(String subjectId) {
        var task = weightSyncTaskStatusRepository.findBySubjectId(subjectId).orElseThrow();
        task.setManualBoost(task.getManualBoost() + 1);

        weightSyncTaskStatusRepository.save(task);
    }
}
