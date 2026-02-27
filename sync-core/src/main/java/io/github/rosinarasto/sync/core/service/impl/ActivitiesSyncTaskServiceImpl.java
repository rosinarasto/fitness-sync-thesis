package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncConfigEntity;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncConfigRepository;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Default {@link ActivitiesSyncTaskService} implementation.
 */
@Service
public class ActivitiesSyncTaskServiceImpl implements ActivitiesSyncTaskService {

    private final ActivitiesSyncConfigRepository activitiesSyncTaskParamRepository;
    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    public ActivitiesSyncTaskServiceImpl(
            ActivitiesSyncConfigRepository activitiesSyncTaskParamRepository,
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository
    ) {
        this.activitiesSyncTaskParamRepository = activitiesSyncTaskParamRepository;
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
    }

    @Override
    public void initActivitiesSyncTask(String subjectId) {
        activitiesSyncTaskStatusRepository.save(new ActivitiesSyncTaskStatusEntity(subjectId));
        activitiesSyncTaskParamRepository.save(new ActivitiesSyncConfigEntity(subjectId));
    }

    @Override
    public List<String> setManualBoost() {
        var tasks = activitiesSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> task.setManualBoost(task.getManualBoost() + 1));

        activitiesSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getSubjectId()).toList();

    }

    @Override
    public void setManualBoostForSubject(String subjectId) {
        var task = activitiesSyncTaskStatusRepository.findBySubjectId(subjectId).orElseThrow();
        task.setManualBoost(task.getManualBoost() + 1);

        activitiesSyncTaskStatusRepository.save(task);
    }
}
